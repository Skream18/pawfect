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
class ReportSubmissionTest extends ReviewIntegrationSupport {
    @Test void reportPagesAreAccessFilteredAndCountsDoNotLeakOtherUsers() {
        var first=moderation.submit(owner,report("wing"));moderation.submit(owner,report("ravi"));
        var page=reportQueries.page(owner,Status.PENDING,null,0,1);assertThat(page.items()).hasSize(1);assertThat(page.total()).isEqualTo(2);assertThat(page.hasNext()).isTrue();assertThat(page.pendingCount()).isEqualTo(2);
        assertThat(reportQueries.page(owner,Status.PENDING,null,1,1).items().getFirst().id()).isNotEqualTo(page.items().getFirst().id());
        assertThat(reportQueries.page(Actor.owner("lin"),Status.PENDING,null,0,20).total()).isZero();
        assertThat(reportQueries.page(sitter,Status.PENDING,null,0,20).items().getFirst().reporterId()).isEmpty();
        moderation.resolve(admin,first.id(),new ResolveRequest(Resolution.DISMISS,"Done",false));
        var updated=reportQueries.page(owner,Status.RESOLVED,null,0,20);assertThat(updated.pendingCount()).isEqualTo(1);assertThat(updated.resolvedCount()).isEqualTo(1);
        assertThat(reportQueries.page(admin,Status.RESOLVED,"wing",0,20).total()).isEqualTo(1);
        assertThatThrownBy(()->reportQueries.page(owner,Status.PENDING,"wing",0,20)).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->reportQueries.page(owner,null,null,-1,20)).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->reportQueries.page(owner,null,null,0,101)).isInstanceOf(ReviewProblem.class);
    }

    @Test void reportsRejectInvalidContextAndDuplicates() {
        assertThatThrownBy(() -> moderation.submit(admin,report("wing"))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.submit(owner,report("mei"))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.submit(owner,report("sam"))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.submit(owner,report("unknown"))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.submit(owner,report("kit"))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.submit(owner,new ReportRequest("missing",null,Reason.CONTENT_VIOLATION,"Details",null))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.submit(owner,new ReportRequest(null,null,Reason.CONTENT_VIOLATION,"Details",null))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> moderation.submit(owner,new ReportRequest("id","wing",Reason.CONTENT_VIOLATION,"Details",null))).isInstanceOf(ReviewProblem.class);
        var r=moderation.submit(owner,report("wing"));assertThatThrownBy(() -> moderation.submit(owner,report("wing"))).isInstanceOf(ReviewProblem.class);
        moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.DISMISS,"No violation.",false));
        assertThat(moderation.submit(owner,report("wing"))).isNotNull();
    }

    @Test void bothPartiesSeeReportsButTargetsCannotSeePrivateReporterDetailsOrEvidence() {
        var r=moderation.submit(owner,report("wing"));
        var received=moderation.list(sitter).getFirst();
        assertThat(received.reporterId()).isEmpty();assertThat(received.reporterName()).isEqualTo("Private");
        assertThat(received.evidence()).isEmpty();assertThat(received.details()).doesNotContain(r.details()).contains("not a finding");
        assertThat(moderation.list(owner).getFirst().details()).isEqualTo(r.details());
        assertThat(moderation.list(Actor.owner("kit"))).isEmpty();
        assertThat(moderation.account(sitter).notices().getFirst().text()).contains("Dear Wing Chan", "not a finding").doesNotContain("Mei Lam");
        assertThat(moderation.account(owner).notices()).hasSize(1);
        assertThatThrownBy(() -> moderation.submit(owner,report("wing"))).isInstanceOf(ReviewProblem.class);
        assertThat(notices.count()).isEqualTo(2);
        moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.DISMISS,"No violation found.",false));
        assertThat(moderation.account(sitter).notices()).hasSize(2);
        assertThat(moderation.list(sitter).getFirst().decision()).isEqualTo("No violation found.");
    }

    @ParameterizedTest(name="review target={0}, account target={1}: accepted={2}")
    @CsvSource({"false,false,false","false,true,true","true,false,true","true,true,false"})
    void reportTargetSelectionTruthTable(boolean hasReview,boolean hasUser,boolean accepted) {
        String reviewId=review(5);
        var input=new ReportRequest(hasReview?reviewId:null,hasUser?"mei":null,Reason.CONTENT_VIOLATION,"Please investigate this content.",List.of());
        if(accepted) {
            var submitted=submission.submit(sitter,input);
            assertThat(submitted.reportedUserId()).isEqualTo("mei");
            assertThat(reports.count()).isEqualTo(1);assertThat(jobs.count()).isEqualTo(3);
        } else {
            assertThatThrownBy(() -> submission.submit(sitter,input)).isInstanceOf(ReviewProblem.class).hasMessageContaining("exactly one");
            assertThat(reports.count()).isZero();assertThat(jobs.count()).isEqualTo(1);
        }
    }

    @Test void secondRecipientNotificationFailureRollsBackReportEvidenceAndFirstNotification() {
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        doAnswer(invocation -> {
            if(calls.incrementAndGet()==2) throw new IllegalStateException("second notification failed");
            // Persist the first message in the real service transaction before failing the second.
            MessageEntity first=invocation.getArgument(0);
            testEntityManager.persist(first);testEntityManager.flush();return first;
        }).when(notices).saveAndFlush(any(MessageEntity.class));
        var proof=new EvidenceInput("proof.pdf","application/pdf",9,"data:application/pdf;base64,JVBERi0xLjcK");
        try {
            assertThatThrownBy(() -> submission.submit(owner,new ReportRequest(null,"wing",Reason.SAFETY_VIOLATION,"Investigate incident.",List.of(proof)))).isInstanceOf(IllegalStateException.class);
            assertThat(calls.get()).isEqualTo(2);
            assertThat(reports.count()).isZero();assertThat(evidence.count()).isZero();
            assertThat(notices.count()).isZero();assertThat(jobs.count()).isZero();
        } finally {reset(notices);}
    }

    @ParameterizedTest(name="{0} text length {1}: accepted={2}")
    @CsvSource({"report,2999,true","report,3000,true","report,3001,false","followup,2999,true","followup,3000,true","followup,3001,false"})
    void reportAndFollowupTextBoundariesAreAtomic(String operation,int length,boolean accepted) {
        if(operation.equals("report")) {
            var input=new ReportRequest(null,"wing",Reason.SAFETY_VIOLATION,"x".repeat(length),List.of());
            if(accepted) assertThat(submission.submit(owner,input).details()).hasSize(length);
            else assertThatThrownBy(() -> submission.submit(owner,input)).isInstanceOf(ReviewProblem.class);
            assertThat(reports.count()).isEqualTo(accepted?1:0);assertThat(jobs.count()).isEqualTo(accepted?2:0);
        } else {
            var r=submission.submit(owner,report("wing"));
            var input=new FollowupRequest(UUID.randomUUID().toString(),"x".repeat(length),List.of());
            if(accepted) assertThat(followupService.append(owner,r.id(),input).text()).hasSize(length);
            else assertThatThrownBy(() -> followupService.append(owner,r.id(),input)).isInstanceOf(ReviewProblem.class);
            assertThat(followups.count()).isEqualTo(accepted?1:0);assertThat(jobs.count()).isEqualTo(2);
        }
    }

    @ParameterizedTest(name="report page size {0}: accepted={1}")
    @CsvSource({"0,false","1,true","100,true","101,false"})
    void reportPageSizeBoundary(int size,boolean accepted) throws Exception {
        mvc.perform(get("/api/reports/page").header(ActorResolver.HEADER,"OWNER:mei").param("size",String.valueOf(size)))
            .andExpect(accepted?status().isOk():status().isBadRequest());
        assertThat(reports.count()).isZero();
    }
}
