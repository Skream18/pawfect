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
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:review-module;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.test.context.jdbc.Sql("/account-directory-fixtures.sql")
abstract class ReviewIntegrationSupport {
    @Autowired ReviewService reviews; @Autowired AccountHistoryService history;
    @Autowired ReportSubmissionService submission; @Autowired ReportDecisionService decisions; @Autowired ReportEvidenceService downloads; @Autowired AccountStatus access;
    final ScenarioActions moderation=new ScenarioActions();
    class ScenarioActions {
        ReportView submit(Actor actor,ReportRequest input){return submission.submit(actor,input);}
        void resolve(Actor actor,String id,ResolveRequest input){decisions.resolve(actor,id,input);}
        java.util.List<ReportView> list(Actor actor){return reportQueries.list(actor);}
        AccountView account(Actor actor){return overview.account(actor);}
        java.util.List<Person> accounts(Actor actor){return overview.accounts(actor);}
        EvidenceEntity download(Actor actor,String id){return downloads.download(actor,id);}
    }
    @Autowired CmdSubmitReview submitReview; @Autowired CmdSubmitReport submitReport; @Autowired CmdHandleReport handleReport;
    @Autowired BookingRepository bookings; @Autowired ReviewRepository rows; @Autowired ReportRepository reports;
    @Autowired EvidenceRepository evidence; @org.springframework.test.context.bean.override.mockito.MockitoSpyBean MessageRepository notices; @Autowired AccountRepository accounts;
    @Autowired hk.pawfect.verification.VerificationRepository verification;
    @Autowired EmailJobRepository jobs; @Autowired MessageReadRepository readStates; @Autowired ReportFollowupRepository followups; @Autowired ReportFollowupService followupService; @Autowired AccountOverviewService overview; @Autowired ReportQueryService reportQueries;
    @Autowired AccountStatus status; @Autowired MockMvc mvc; @Autowired EmailOutbox outbox; @Autowired DemoClock clock;
    @MockitoBean EmailGateway email;
    final Actor owner=Actor.owner("mei"), sitter=Actor.sitter("wing"), admin=Actor.admin("sam");
    @BeforeEach void clean() {evidence.deleteAll();followups.deleteAll();readStates.deleteAll();jobs.deleteAll();notices.deleteAll();reports.deleteAll();rows.deleteAll();accounts.deleteAll();clock.setOffsetMs(0);reset(email);}
    String booking(String ownerId,String sitterId,BookingStatus state,boolean reviewed) {
        Instant at=Instant.now().minusSeconds(864000);String id=UUID.randomUUID().toString();
        bookings.save(Booking.reconstitute(id,ownerId,sitterId,"Bao",LocalDate.now().minusDays(7),LocalDate.now().minusDays(5),Money.hkd(22000),Money.hkd(44000),Money.hkd(4400),at,at.plusSeconds(86400),state,at.plusSeconds(60),at.plusSeconds(86400),null,null,at.plusSeconds(86400),at.plusSeconds(172800),false,reviewed,List.of()));return id;
    }
    ReportRequest report(String user) {return new ReportRequest(null,user,Reason.SERVICE_DISPUTE,"Care instructions were not followed.",List.of());}
    String review(int stars) {String id=booking("mei","wing",BookingStatus.COMPLETED,false);submitReview.execute(owner,id,new ReviewRequest(stars," Good care. "));return rows.findByBookingId(id).orElseThrow().id;}

    boolean attempt(String id) {try {reviews.submit(owner,id,new ReviewRequest(5,null));return true;}catch(RuntimeException e){return false;}}

    @Autowired org.springframework.jdbc.core.JdbcTemplate testDatabase;
    @jakarta.persistence.PersistenceContext jakarta.persistence.EntityManager testEntityManager;

}
