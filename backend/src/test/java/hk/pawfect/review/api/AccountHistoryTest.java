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
class AccountHistoryTest extends ReviewIntegrationSupport {
    @Test void accountHistoryIsAdminOnlyAndSourceAware() {
        review(5);var r=moderation.submit(owner,report("wing"));moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.WARN,"Warning.",false));
        assertThatThrownBy(() -> history.history(owner,"wing")).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> history.history(admin,"missing")).isInstanceOf(ReviewProblem.class);
        var h=history.history(admin,"wing");assertThat(h.activities()).extracting(Activity::kind).contains("BOOKING","REVIEW","REPORT");assertThat(h.limitations()).anyMatch(t -> t.contains("Messages"));
        assertThat(moderation.accounts(admin)).extracting(Person::id).contains("mei","wing");
        assertThatThrownBy(() -> moderation.accounts(owner)).isInstanceOf(ReviewProblem.class);
    }

    @Test void knownHistoryIncludesPaymentAndVerificationSources() {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);var b=bookings.findById(id).orElseThrow();
        bookings.save(Booking.reconstitute(b.id(),b.ownerId(),b.sitterId(),b.pets(),b.startDate(),b.endDate(),b.nightlyRate(),b.subtotal(),b.serviceFee(),b.sentAt(),b.replyDeadline(),b.status(),b.confirmedAt(),b.paymentDeadline(),null,null,b.checkedInAt(),b.completedAt(),false,false,List.of(hk.pawfect.payment.Transaction.charge(hk.pawfect.payment.PaymentMethod.CARD,Money.hkd(44000),Instant.now()))));
        verification.save(hk.pawfect.verification.VerificationApplication.submit("v-"+UUID.randomUUID(),"wing",List.of(hk.pawfect.verification.VerificationDocument.of(hk.pawfect.verification.DocumentKind.GOVERNMENT_ID,"id.pdf","application/pdf",new byte[]{1}),hk.pawfect.verification.VerificationDocument.of(hk.pawfect.verification.DocumentKind.PROOF_OF_ADDRESS,"address.pdf","application/pdf",new byte[]{2})),Instant.now()));
        assertThat(history.history(admin,"wing").activities()).extracting(Activity::kind).contains("PAYMENT","VERIFICATION");
    }
}
