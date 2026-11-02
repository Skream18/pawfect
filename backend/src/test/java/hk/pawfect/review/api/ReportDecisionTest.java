package hk.pawfect.review.api;
import hk.pawfect.review.command.CmdSubmitReview;
import hk.pawfect.review.persistence.ReviewEntity;
import hk.pawfect.review.persistence.ReviewRepository;
import hk.pawfect.review.service.ReviewService;
import hk.pawfect.review.service.AccountHistoryService;
import hk.pawfect.review.service.AccountOverviewService;
import hk.pawfect.review.persistence.AccountRepository;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.notification.EmailGateway;
import hk.pawfect.review.persistence.EmailJobEntity;
import hk.pawfect.review.persistence.EmailJobRepository;
import hk.pawfect.review.notification.EmailOutbox;
import hk.pawfect.review.persistence.MessageEntity;
import hk.pawfect.review.persistence.MessageReadRepository;
import hk.pawfect.review.persistence.MessageRepository;
import hk.pawfect.review.command.CmdHandleReport;
import hk.pawfect.review.command.CmdSubmitReport;
import hk.pawfect.review.persistence.EvidenceEntity;
import hk.pawfect.review.persistence.EvidenceRepository;
import hk.pawfect.review.service.ReportDecisionService;
import hk.pawfect.review.service.ReportEvidenceService;
import hk.pawfect.review.persistence.ReportFollowupRepository;
import hk.pawfect.review.service.ReportFollowupService;
import hk.pawfect.review.service.ReportQueryService;
import hk.pawfect.review.persistence.ReportRepository;
import hk.pawfect.review.service.ReportSubmissionService;

import hk.pawfect.booking.*;
import hk.pawfect.shared.*;
import hk.pawfect.config.DemoClock;
import hk.pawfect.api.ActorResolver;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static hk.pawfect.review.api.ReviewViews.*;
/** Focused integration tests using the shared isolated Spring/H2 fixture. */
class ReportDecisionTest extends ReviewIntegrationSupport {
    @Test void decisionsRequireAdminAndDoNotPartiallyApply() {
        var r=moderation.submit(owner,report("wing"));
        assertThatThrownBy(() -> moderation.resolve(owner,r.id(),new ResolveRequest(Resolution.SUSPEND,"Bad",false))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.DISMISS,"No",true))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.REMOVE_REVIEW,"Remove",true))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.resolve(admin,r.id(),new ResolveRequest(null,"Details",false))).isInstanceOf(ReviewProblem.class);
        assertThat(reports.findById(r.id()).orElseThrow().status).isEqualTo("PENDING");assertThat(notices.count()).isEqualTo(2);assertThat(status.suspended("wing")).isFalse();
    }

    @ParameterizedTest @EnumSource(value=Resolution.class,names={"DISMISS","WARN","SUSPEND"}) void decisionsPersistAndNotifyOnce(Resolution resolution) {
        var r=moderation.submit(owner,report("wing"));moderation.resolve(admin,r.id(),new ResolveRequest(resolution,"Investigation finished.",false));
        assertThat(status.suspended("wing")).isEqualTo(resolution==Resolution.SUSPEND);
        assertThat(moderation.account(owner).notices()).hasSize(2);
        long count=notices.count();assertThat(count).isEqualTo(4);
        assertThatThrownBy(() -> moderation.resolve(admin,r.id(),new ResolveRequest(resolution,"Again",false))).isInstanceOf(ReviewProblem.class);assertThat(notices.count()).isEqualTo(count);
    }

    @Test void suspensionIsEnforcedAtSharedApiBoundaryButPersonalStatusIsReadable() throws Exception {
        var r=moderation.submit(owner,report("wing"));moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.SUSPEND,"Confirmed.",false));
        mvc.perform(get("/api/bookings").header(ActorResolver.HEADER,"SITTER:wing")).andExpect(status().isForbidden());
        mvc.perform(get("/api/account/status").header(ActorResolver.HEADER,"SITTER:wing")).andExpect(status().isOk()).andExpect(jsonPath("$.suspended").value(true));
        mvc.perform(get("/api/reports").header(ActorResolver.HEADER,"SITTER:wing")).andExpect(status().isOk()).andExpect(jsonPath("$[0].reporterId").value(""));
        mvc.perform(post("/api/reports").header(ActorResolver.HEADER,"SITTER:wing").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
    }

    @Test @Timeout(20)
    void competingReportDecisionsProduceOneOutcomeAndOnePairOfNotifications() throws Exception {
        var report=moderation.submit(owner,report("wing"));
        var ready=new CountDownLatch(2);var start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            Callable<Boolean> resolve=() -> {
                ready.countDown();assertThat(start.await(5,TimeUnit.SECONDS)).isTrue();
                try {decisions.resolve(admin,report.id(),new ResolveRequest(Resolution.WARN,"Investigation completed.",false));return true;}
                catch(ReviewProblem conflict) {assertThat(conflict.getMessage()).contains("already been resolved");return false;}
            };
            var first=pool.submit(resolve);var second=pool.submit(resolve);
            assertThat(ready.await(5,TimeUnit.SECONDS)).isTrue();start.countDown();
            assertThat(first.get(10,TimeUnit.SECONDS)^second.get(10,TimeUnit.SECONDS)).isTrue();
        } finally {start.countDown();}
        assertThat(reports.findById(report.id()).orElseThrow().status).isEqualTo("RESOLVED");
        assertThat(notices.count()).isEqualTo(4);assertThat(jobs.count()).isEqualTo(4);
    }

    @Test void failedDecisionNotificationRollsBackSuspensionAndKeepsReportPending() {
        var report=moderation.submit(owner,report("wing"));
        doThrow(new IllegalStateException("notification unavailable")).when(notices).saveAndFlush(any(MessageEntity.class));
        try {
            assertThatThrownBy(() -> decisions.resolve(admin,report.id(),new ResolveRequest(Resolution.SUSPEND,"Confirmed violation.",false))).isInstanceOf(IllegalStateException.class);
            assertThat(reports.findById(report.id()).orElseThrow().status).isEqualTo("PENDING");
            assertThat(status.suspended("wing")).isFalse();
            assertThat(notices.count()).isEqualTo(2);assertThat(jobs.count()).isEqualTo(2);
        } finally {reset(notices);}
    }

    @Test void resolvingAnotherReportDoesNotRewriteFirstRemovalAudit() {
        String reviewId=review(4);
        var first=submission.submit(sitter,new ReportRequest(reviewId,null,Reason.CONTENT_VIOLATION,"Investigate content.",List.of()));
        var second=submission.submit(Actor.owner("kit"),new ReportRequest(reviewId,null,Reason.CONTENT_VIOLATION,"Same content concern.",List.of()));
        decisions.resolve(admin,first.id(),new ResolveRequest(Resolution.REMOVE_REVIEW,"Confirmed.",true));
        Instant removed=rows.findById(reviewId).orElseThrow().removedAt;
        clock.setOffsetMs(60000);
        decisions.resolve(admin,second.id(),new ResolveRequest(Resolution.REMOVE_REVIEW,"Also confirmed.",true));
        assertThat(rows.findById(reviewId).orElseThrow().removedAt).isEqualTo(removed);
        assertThat(reports.findById(second.id()).orElseThrow().status).isEqualTo("RESOLVED");
    }

    @ParameterizedTest(name="decision explanation length {0}: accepted={1}")
    @CsvSource({"1999,true","2000,true","2001,false"})
    void decisionExplanationBoundaryDoesNotPartiallyResolve(int length,boolean accepted) {
        var r=submission.submit(owner,report("wing"));
        var input=new ResolveRequest(Resolution.WARN,"x".repeat(length),false);
        if(accepted) {
            decisions.resolve(admin,r.id(),input);
            assertThat(reports.findById(r.id()).orElseThrow().decision).hasSize(length);
            assertThat(jobs.count()).isEqualTo(4);
        } else {
            assertThatThrownBy(() -> decisions.resolve(admin,r.id(),input)).isInstanceOf(ReviewProblem.class);
            assertThat(reports.findById(r.id()).orElseThrow().status).isEqualTo("PENDING");
            assertThat(jobs.count()).isEqualTo(2);
        }
    }
}
