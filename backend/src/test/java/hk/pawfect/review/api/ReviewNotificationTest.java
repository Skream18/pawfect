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
class ReviewNotificationTest extends ReviewIntegrationSupport {
    @Test void readReceiptsPersistPerRecipientWithoutChangingEmailDelivery() {
        var r=moderation.submit(owner,report("wing"));var m=moderation.account(owner).notices().getFirst();
        overview.markRead(owner,new ReadRequest(List.of(m.id())));overview.markRead(owner,new ReadRequest(List.of(m.id())));
        assertThat(readStates.count()).isEqualTo(1);
        assertThat(moderation.account(owner).notices().getFirst().readAt()).isNotNull();
        assertThat(moderation.account(sitter).notices().getFirst().readAt()).isNull();
        assertThat(jobs.findById(m.id()).orElseThrow().status).isEqualTo("PENDING");
    }

    @Test void ownerReadingTheirSentReviewDoesNotCreateReadOrEmailJobs() {
        review(4);var m=moderation.account(owner).notices().getFirst();overview.markRead(owner,new ReadRequest(List.of(m.id())));
        assertThat(readStates.count()).isZero();assertThat(jobs.count()).isEqualTo(1);assertThat(jobs.findAll().getFirst().userId).isEqualTo("wing");
    }

    @Test void readBatchIsAuthorizedAndAtomic() {
        moderation.submit(owner,report("wing"));var mine=moderation.account(owner).notices().getFirst();var theirs=moderation.account(sitter).notices().getFirst();
        assertThatThrownBy(()->overview.markRead(owner,new ReadRequest(List.of(mine.id(),theirs.id())))).isInstanceOf(ReviewProblem.class);
        assertThat(readStates.count()).isZero();
        assertThatThrownBy(()->overview.markRead(owner,new ReadRequest(List.of(" ")))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->overview.markRead(owner,new ReadRequest(List.of("missing")))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->overview.markRead(owner,new ReadRequest(null))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->overview.markRead(owner,new ReadRequest(java.util.Collections.nCopies(101,mine.id())))).isInstanceOf(ReviewProblem.class);
    }

    @Test void suspendedUsersCanPersistReadReceipts() throws Exception {
        var r=moderation.submit(owner,report("wing"));moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.SUSPEND,"Confirmed",false));
        String id=moderation.account(sitter).notices().getFirst().id();
        mvc.perform(post("/api/account/messages/read").header(ActorResolver.HEADER,"SITTER:wing").contentType(MediaType.APPLICATION_JSON).content(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(new ReadRequest(List.of(id))))).andExpect(status().isNoContent());
        assertThat(readStates.findByUserId("wing")).hasSize(1);
    }

    @Test void dueJobQueryExcludesHistoricalDeliveredFailedAndFutureJobsAndHasABatchLimit() {
        moderation.submit(owner,report("wing"));moderation.submit(owner,report("ravi"));
        var all=jobs.findAll();for(var j:all){j.nextAttemptAt=clock.instant().minusSeconds(60);jobs.save(j);}
        var done=all.get(0);done.status="SENT";jobs.save(done);var failed=all.get(1);failed.status="FAILED";jobs.save(failed);var future=all.get(2);future.nextAttemptAt=clock.instant().plusSeconds(60);jobs.save(future);
        var eligible=jobs.findDueIds(clock.instant(),org.springframework.data.domain.PageRequest.of(0,1));assertThat(eligible).containsExactly(all.get(3).id);
        var legacy=new EmailJobEntity();legacy.id="legacy-paused";legacy.messageId=all.get(3).messageId;legacy.userId="paused-user";legacy.subject="Legacy";legacy.status="PENDING";legacy.nextAttemptAt=clock.instant().minusSeconds(3600);jobs.saveAndFlush(legacy);
        assertThat(jobs.findDueIds(clock.instant(),org.springframework.data.domain.PageRequest.of(0,25))).doesNotContain("legacy-paused",done.id,failed.id,future.id);
    }

    @Test void reviewMessageIsSharedButOnlyTheSitterHasAnEmailJob() {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        submitReview.execute(owner,id,new ReviewRequest(4,"Helpful care."));
        var inbox=moderation.account(sitter).notices();assertThat(inbox).hasSize(1);
        var notice=inbox.getFirst();assertThat(notice.senderUserId()).isEqualTo("mei");
        assertThat(notice.reviewId()).isEqualTo(rows.findByBookingId(id).orElseThrow().id);
        assertThat(notice.text()).contains("Automatic review update","Mei Lam","4 out of 5","Helpful care.",id);
        assertThat(notice.emailStatus()).isEqualTo("PENDING");assertThat(moderation.account(owner).notices()).hasSize(1);
        assertThat(moderation.account(owner).notices().getFirst().id()).isEqualTo(notice.id());
        assertThat(moderation.account(owner).notices().getFirst().userId()).isEqualTo("wing");
        assertThat(moderation.account(Actor.owner("lin")).notices()).isEmpty();
        assertThatThrownBy(() -> submitReview.execute(owner,id,new ReviewRequest(5,null))).isInstanceOf(ReviewProblem.class);
        assertThat(notices.count()).isEqualTo(1);verifyNoInteractions(email);
    }

    @Test void missingMailConfigurationLeavesAnHonestPendingState() {
        var r=moderation.submit(owner,report("wing"));moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.DISMISS,"No violation.",false));
        String id=notices.findAll().getFirst().id;when(email.configured()).thenReturn(false);outbox.deliver(id);
        var n=jobs.findById(id).orElseThrow();assertThat(n.status).isEqualTo("WAITING_CONFIGURATION");assertThat(n.attempts).isZero();verify(email,never()).send(anyString(),anyString(),anyString());
    }

    @Test void absentRecipientIsNotReportedAsDelivered() {
        var r=moderation.submit(owner,report("wing"));moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.DISMISS,"No violation.",false));
        when(email.configured()).thenReturn(true);var n=notices.findAll().getFirst();outbox.deliver(n.id);
        assertThat(jobs.findById(n.id).orElseThrow().status).isEqualTo("WAITING_RECIPIENT");
        outbox.deliver(n.id);outbox.deliver("missing");
    }

    @Test void reportLifecycleEmailsBothDatabaseRecipientsOnceAndPreservesMessages() {
        testDatabase.update("update pf_directory_accounts set email=? where id=?","mei@example.test","mei");
        testDatabase.update("update pf_directory_accounts set email=? where id=?","wing@example.test","wing");
        try {
            when(email.configured()).thenReturn(true);
            when(email.send(anyString(),anyString(),anyString())).thenReturn(new EmailGateway.Receipt("<captured@example.test>","250 accepted"));
            var report=submission.submit(owner,report("wing"));
            // A source message and its pending delivery job are committed together.
            assertThat(notices.count()).isEqualTo(2);assertThat(jobs.count()).isEqualTo(2);
            jobs.findAll().forEach(j -> outbox.deliver(j.id));
            decisions.resolve(admin,report.id(),new ResolveRequest(Resolution.WARN,"Investigation completed.",false));
            jobs.findAll().forEach(j -> outbox.deliver(j.id));
            jobs.findAll().forEach(j -> outbox.deliver(j.id));
            assertThat(jobs.findAll()).allSatisfy(j -> {assertThat(j.status).isEqualTo("SENT");assertThat(j.attempts).isEqualTo(1);});
            assertThat(notices.count()).isEqualTo(4);
            verify(email).send(eq("mei@example.test"),eq("Pawfect report received - investigation pending"),anyString());
            verify(email).send(eq("wing@example.test"),eq("Pawfect report received - investigation pending"),anyString());
            verify(email).send(eq("mei@example.test"),eq("Pawfect report investigation outcome"),anyString());
            verify(email).send(eq("wing@example.test"),eq("Pawfect report investigation outcome"),anyString());
            verify(email,times(4)).send(anyString(),anyString(),anyString());
            assertThat(overview.account(owner).notices()).hasSize(2);
            assertThat(overview.account(sitter).notices()).hasSize(2);
        } finally {
            testDatabase.update("update pf_directory_accounts set email=null where id in ('mei','wing')");
        }
    }

    @Test void emailSetupHttpEndpointsRequireAdminAndUseServerRecipients() throws Exception {
        when(email.configured()).thenReturn(true);
        when(email.send(anyString(),anyString(),anyString())).thenReturn(new EmailGateway.Receipt("<local@example.test>","250 accepted"));
        testDatabase.update("update pf_directory_accounts set email=? where id=?","mei@example.test","mei");
        try {
            mvc.perform(get("/api/admin/email/status").header(ActorResolver.HEADER,"ADMIN:sam"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.configured").value(true));
            mvc.perform(get("/api/admin/email/status").header(ActorResolver.HEADER,"OWNER:mei")).andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/email/test/mei").header(ActorResolver.HEADER,"OWNER:mei")).andExpect(status().isForbidden());
            verify(email,never()).send(anyString(),anyString(),anyString());
            mvc.perform(post("/api/admin/email/test/mei").header(ActorResolver.HEADER,"ADMIN:sam").param("note","Local transport test"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));
            verify(email).send(eq("mei@example.test"),startsWith("Pawfect email setup test"),contains("Local transport test"));
        } finally {testDatabase.update("update pf_directory_accounts set email=null where id='mei'");}
    }
}
