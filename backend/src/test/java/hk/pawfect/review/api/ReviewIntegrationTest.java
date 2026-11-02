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
class ReviewIntegrationTest {
    @Autowired ReviewService reviews; @Autowired AccountHistoryService history;
    @Autowired ReportSubmissionService submission; @Autowired ReportDecisionService decisions; @Autowired ReportEvidenceService downloads; @Autowired AccountStatus access;
    private final ScenarioActions moderation=new ScenarioActions();
    private class ScenarioActions {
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
    @Test void dueJobQueryExcludesHistoricalDeliveredFailedAndFutureJobsAndHasABatchLimit() {
        moderation.submit(owner,report("wing"));moderation.submit(owner,report("ravi"));
        var all=jobs.findAll();for(var j:all){j.nextAttemptAt=clock.instant().minusSeconds(60);jobs.save(j);}
        var done=all.get(0);done.status="SENT";jobs.save(done);var failed=all.get(1);failed.status="FAILED";jobs.save(failed);var future=all.get(2);future.nextAttemptAt=clock.instant().plusSeconds(60);jobs.save(future);
        var eligible=jobs.findDueIds(clock.instant(),org.springframework.data.domain.PageRequest.of(0,1));assertThat(eligible).containsExactly(all.get(3).id);
        var legacy=new EmailJobEntity();legacy.id="legacy-paused";legacy.messageId=all.get(3).messageId;legacy.userId="paused-user";legacy.subject="Legacy";legacy.status="PENDING";legacy.nextAttemptAt=clock.instant().minusSeconds(3600);jobs.saveAndFlush(legacy);
        assertThat(jobs.findDueIds(clock.instant(),org.springframework.data.domain.PageRequest.of(0,25))).doesNotContain("legacy-paused",done.id,failed.id,future.id);
    }
    @Test void reporterCanAppendPrivateInformationAndEvidenceWithoutChangingOriginalReport() {
        var r=moderation.submit(owner,report("wing"));String key=UUID.randomUUID().toString();var file=new EvidenceInput("proof.pdf","application/pdf",9,"data:application/pdf;base64,JVBERi0xLjcK");
        var request=new FollowupRequest(key,"Additional facts",List.of(file));var u=followupService.append(owner,r.id(),request);
        assertThat(u.evidence()).hasSize(1);assertThat(reports.findById(r.id()).orElseThrow().details).isEqualTo(r.details());assertThat(jobs.count()).isEqualTo(2);
        assertThat(history.history(admin,"wing").activities()).anyMatch(a->a.title().equals("Additional report information"));
        assertThat(followupService.list(owner,r.id(),0,10).items()).hasSize(1);assertThat(followupService.list(admin,r.id(),0,10).evidenceCount()).isEqualTo(1);
        assertThatThrownBy(()->followupService.list(sitter,r.id(),0,10)).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->followupService.append(sitter,r.id(),request)).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->followupService.append(admin,r.id(),request)).isInstanceOf(ReviewProblem.class);
        String evidenceId=u.evidence().getFirst().id();assertThat(moderation.download(owner,evidenceId).content).hasSize(9);
        assertThatThrownBy(()->moderation.download(sitter,evidenceId)).isInstanceOf(ReviewProblem.class);
        assertThat(followupService.append(owner,r.id(),request).id()).isEqualTo(u.id());assertThat(followups.count()).isEqualTo(1);assertThat(evidence.count()).isEqualTo(1);
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(key,"Changed",List.of(file)))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(key,"Additional facts",List.of()))).isInstanceOf(ReviewProblem.class);
    }
    @Test void followupsEnforceTotalEvidenceLimitAndRejectResolvedReports() {
        var file=new EvidenceInput("proof.pdf","application/pdf",9,"data:application/pdf;base64,JVBERi0xLjcK");var r=moderation.submit(owner,new ReportRequest(null,"wing",Reason.SAFETY_VIOLATION,"Original",List.of(file)));
        followupService.append(owner,r.id(),new FollowupRequest(UUID.randomUUID().toString(),"More",List.of(file,file)));
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(UUID.randomUUID().toString(),"Too many",List.of(file)))).isInstanceOf(ReviewProblem.class);
        assertThat(followups.count()).isEqualTo(1);assertThat(evidence.count()).isEqualTo(3);
        moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.DISMISS,"Closed",false));
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(UUID.randomUUID().toString(),"Late",null))).isInstanceOf(ReviewProblem.class);
        assertThat(followupService.list(owner,r.id(),0,10).items()).hasSize(1);
    }
    @ParameterizedTest @NullSource @ValueSource(strings={""," ","x"}) void invalidFollowupInputsAreRejected(String text) {
        var r=moderation.submit(owner,report("wing"));String key="x".equals(text)?"invalid":UUID.randomUUID().toString();
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(key,text,null))).isInstanceOf(ReviewProblem.class);assertThat(followups.count()).isZero();
    }
    @Test void followupAndResolutionUseTheSameLockAndNeverModifyAResolvedReport() throws Exception {
        var r=moderation.submit(owner,report("wing"));
        try(var pool=Executors.newFixedThreadPool(2)){
            var tasks=List.<Callable<Boolean>>of(()->{try{followupService.append(owner,r.id(),new FollowupRequest(UUID.randomUUID().toString(),"Facts",null));return true;}catch(ReviewProblem e){return false;}},()->{moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.DISMISS,"Complete",false));return true;});
            var result=pool.invokeAll(tasks);boolean appended=result.get(0).get();assertThat(result.get(1).get()).isTrue();assertThat(followups.count()).isEqualTo(appended?1:0);
        }
        assertThat(reports.findById(r.id()).orElseThrow().status).isEqualTo("RESOLVED");
    }
    @Test void reviewPersistsWithTheBookingAndCannotBeEditedOrRepeated() {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);submitReview.execute(owner,id,new ReviewRequest(5," Good care. "));
        assertThat(reviews.forBooking(sitter,id).review().comment()).isEqualTo("Good care.");
        assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isTrue();
        assertThatThrownBy(() -> reviews.submit(owner,id,new ReviewRequest(4,null))).isInstanceOf(ReviewProblem.class);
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
    @Test void blankReviewCommentIsHandledWithoutInventingFeedback() {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        submitReview.execute(owner,id,new ReviewRequest(5,null));
        assertThat(moderation.account(sitter).notices().getFirst().text()).contains("No written comment was provided.");
    }
    @Test void notificationFailureRollsBackReviewAndBookingFlag() {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        doThrow(new IllegalStateException("outbox unavailable")).when(notices).saveAndFlush(any(MessageEntity.class));
        try {
            assertThatThrownBy(() -> submitReview.execute(owner,id,new ReviewRequest(4,"Test"))).isInstanceOf(IllegalStateException.class);
            assertThat(rows.findByBookingId(id)).isEmpty();assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isFalse();
            assertThat(notices.count()).isZero();
        } finally { reset(notices); }
    }
    @ParameterizedTest @NullSource @ValueSource(ints={-1,0,6,100}) void rejectsInvalidRating(Integer rating) {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        assertThatThrownBy(() -> reviews.submit(owner,id,new ReviewRequest(rating,null))).isInstanceOf(ReviewProblem.class);
        assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isFalse();assertThat(rows.count()).isZero();
    }
    @ParameterizedTest @EnumSource(value=BookingStatus.class,names={"COMPLETED"},mode=EnumSource.Mode.EXCLUDE) void onlyCompletedBookingsCanBeReviewed(BookingStatus state) {
        String id=booking("mei","wing",state,false);assertThatThrownBy(() -> reviews.submit(owner,id,new ReviewRequest(5,null))).isInstanceOf(ReviewProblem.class);
    }
    @Test void reviewNeedsCorrectOwnerAndExistingBooking() {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        assertThatThrownBy(() -> reviews.submit(sitter,id,new ReviewRequest(5,null))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> reviews.submit(Actor.owner("kit"),id,new ReviewRequest(5,null))).isInstanceOf(BookingNotFoundException.class);
        assertThatThrownBy(() -> reviews.submit(owner,"missing",new ReviewRequest(5,null))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> reviews.submit(owner,id,null)).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> reviews.submit(owner,id,new ReviewRequest(5,"x".repeat(3001)))).isInstanceOf(ReviewProblem.class);
    }
    @Test void legacyReviewedBookingsAreNotInventedOrReopened() {
        String id=booking("mei","wing",BookingStatus.COMPLETED,true);var result=reviews.forBooking(owner,id);
        assertThat(result.reviewRecorded()).isTrue();assertThat(result.review()).isNull();
        assertThatThrownBy(() -> reviews.submit(owner,id,new ReviewRequest(5,null))).isInstanceOf(ReviewProblem.class);
    }
    @Test void averageAppearsAtThreeAndRecalculatesAfterRemoval() {
        String first=review(1);review(4);assertThat(reviews.summary("wing").averageRating()).isNull();review(5);
        assertThat(reviews.summary("wing").averageRating()).isEqualTo(3.3);
        var report=submitReport.execute(sitter,new ReportRequest(first,null,Reason.CONTENT_VIOLATION,"Investigate false content.",null));
        handleReport.execute(admin,report.id(),new ResolveRequest(Resolution.REMOVE_REVIEW,"Violation confirmed.",true));
        assertThat(reviews.summary("wing").reviewCount()).isEqualTo(2);assertThat(reviews.summary("wing").averageRating()).isNull();
        var row=rows.findById(first).orElseThrow();assertThat(row.removedAt).isNotNull();
        assertThatThrownBy(() -> reviews.submit(owner,row.bookingId,new ReviewRequest(5,null))).isInstanceOf(ReviewProblem.class);
        assertThat(reviews.forBooking(owner,row.bookingId).review().comment()).isNull();
    }
    @Test void reportAndEvidenceArePrivateAndDurable() throws Exception {
        var file=new EvidenceInput("proof.pdf","application/pdf",9,"data:application/pdf;base64,JVBERi0xLjcK");
        var report=submitReport.execute(owner,new ReportRequest(null,"wing",Reason.SAFETY_VIOLATION,"Investigate this incident.",List.of(file)));
        assertThat(report.evidence()).hasSize(1);assertThat(moderation.list(sitter).getFirst().evidence()).isEmpty();assertThat(moderation.list(Actor.owner("kit"))).isEmpty();
        String id=report.evidence().getFirst().id();assertThat(moderation.download(owner,id).content).hasSize(9);
        assertThatThrownBy(() -> moderation.download(sitter,id)).isInstanceOf(ReviewProblem.class);
        mvc.perform(get("/api/reports/evidence/{id}",id).header(ActorResolver.HEADER,"ADMIN:sam")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(content().contentType("application/pdf"))
            .andExpect(content().bytes(java.util.Base64.getDecoder().decode("JVBERi0xLjcK")));
        mvc.perform(get("/api/reports/evidence/{id}",id).header(ActorResolver.HEADER,"OWNER:kit")).andExpect(status().isForbidden());
        assertThat(reports.findById(report.id())).isPresent();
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
    @Test void accountHistoryIsAdminOnlyAndSourceAware() {
        review(5);var r=moderation.submit(owner,report("wing"));moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.WARN,"Warning.",false));
        assertThatThrownBy(() -> history.history(owner,"wing")).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> history.history(admin,"missing")).isInstanceOf(ReviewProblem.class);
        var h=history.history(admin,"wing");assertThat(h.activities()).extracting(Activity::kind).contains("BOOKING","REVIEW","REPORT");assertThat(h.limitations()).anyMatch(t -> t.contains("Messages"));
        assertThat(moderation.accounts(admin)).extracting(Person::id).contains("mei","wing");
        assertThatThrownBy(() -> moderation.accounts(owner)).isInstanceOf(ReviewProblem.class);
    }
    @Test void concurrentReviewsOnlyCommitOnce() throws Exception {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var tasks=List.<Callable<Boolean>>of(() -> attempt(id),() -> attempt(id));
            var result=pool.invokeAll(tasks);assertThat(result.get(0).get() ^ result.get(1).get()).isTrue();
        }
        assertThat(rows.findByBookingId(id)).isPresent();
    }
    boolean attempt(String id) {try {reviews.submit(owner,id,new ReviewRequest(5,null));return true;}catch(RuntimeException e){return false;}}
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
    @Test void everyPublicModuleEndpointHasAWorkingContract() throws Exception {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        mvc.perform(post("/api/bookings/{id}/review",id).header(ActorResolver.HEADER,"OWNER:mei").contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5,\"comment\":\"Great care\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/bookings/{id}/review",id).header(ActorResolver.HEADER,"OWNER:mei")).andExpect(status().isOk()).andExpect(jsonPath("$.review.rating").value(5));
        mvc.perform(get("/api/sitters/wing/reviews")).andExpect(status().isOk()).andExpect(jsonPath("$.reviewCount").value(1));
        var response=mvc.perform(post("/api/reports").header(ActorResolver.HEADER,"SITTER:wing").contentType(MediaType.APPLICATION_JSON).content("{\"reviewId\":\""+rows.findByBookingId(id).orElseThrow().id+"\",\"reason\":\"CONTENT_VIOLATION\",\"details\":\"Investigate this review.\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String reportId=new com.fasterxml.jackson.databind.ObjectMapper().readTree(response).get("id").asText();
        mvc.perform(get("/api/reports").header(ActorResolver.HEADER,"ADMIN:sam")).andExpect(status().isOk());
        mvc.perform(post("/api/reports/{id}/resolve",reportId).header(ActorResolver.HEADER,"ADMIN:sam").contentType(MediaType.APPLICATION_JSON).content("{\"resolution\":\"REMOVE_REVIEW\",\"decision\":\"Violation found.\"}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/accounts").header(ActorResolver.HEADER,"ADMIN:sam")).andExpect(status().isOk());
        mvc.perform(get("/api/admin/accounts/mei/history").header(ActorResolver.HEADER,"ADMIN:sam")).andExpect(status().isOk()).andExpect(jsonPath("$.activities").isArray());
        mvc.perform(get("/api/account/status").header(ActorResolver.HEADER,"OWNER:mei")).andExpect(status().isOk()).andExpect(jsonPath("$.notices[0].emailStatus").value("PENDING"));
    }
    @Test void knownHistoryIncludesPaymentAndVerificationSources() {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);var b=bookings.findById(id).orElseThrow();
        bookings.save(Booking.reconstitute(b.id(),b.ownerId(),b.sitterId(),b.pets(),b.startDate(),b.endDate(),b.nightlyRate(),b.subtotal(),b.serviceFee(),b.sentAt(),b.replyDeadline(),b.status(),b.confirmedAt(),b.paymentDeadline(),null,null,b.checkedInAt(),b.completedAt(),false,false,List.of(hk.pawfect.payment.Transaction.charge(hk.pawfect.payment.PaymentMethod.CARD,Money.hkd(44000),Instant.now()))));
        verification.save(hk.pawfect.verification.VerificationApplication.submit("v-"+UUID.randomUUID(),"wing",List.of("id.pdf"),Instant.now()));
        assertThat(history.history(admin,"wing").activities()).extracting(Activity::kind).contains("PAYMENT","VERIFICATION");
    }
    @Test void invalidEvidenceRollsBackTheWholeReport() {
        assertThatThrownBy(() -> moderation.submit(owner,new ReportRequest(null,"wing",Reason.SAFETY_VIOLATION,"Details",List.of(new EvidenceInput("bad.html","text/html",1,"x"))))).isInstanceOf(ReviewProblem.class);
        assertThat(reports.count()).isZero();assertThat(evidence.count()).isZero();
    }

    @Test void packagedFrontendRoutesForwardToTheApp() throws Exception {
        mvc.perform(get("/admin/reports")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }

    @Test void fractionalRatingsAreRejectedByTheServerWithoutCoercion() throws Exception {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        mvc.perform(post("/api/bookings/{id}/review",id).header(ActorResolver.HEADER,"OWNER:mei").contentType(MediaType.APPLICATION_JSON).content("{\"rating\":2.5}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").exists());
        assertThat(rows.findByBookingId(id)).isEmpty();assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isFalse();
    }


    @ParameterizedTest(name="review comment length {0}: accepted={1}")
    @CsvSource({"2999,true", "3000,true", "3001,false"})
    void reviewCommentLengthBoundaryIsAtomic(int length, boolean accepted) {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        if(accepted) {
            submitReview.execute(owner,id,new ReviewRequest(5,"x".repeat(length)));
            assertThat(rows.findByBookingId(id).orElseThrow().comment).hasSize(length);
            assertThat(jobs.count()).isEqualTo(1);
        } else {
            assertThatThrownBy(() -> submitReview.execute(owner,id,new ReviewRequest(5,"x".repeat(length)))).isInstanceOf(ReviewProblem.class);
            assertThat(rows.findByBookingId(id)).isEmpty();
            assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isFalse();
            assertThat(notices.count()).isZero();assertThat(jobs.count()).isZero();
        }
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

    @ParameterizedTest(name="completed={0}, reviewed flag={1}, stored review={2}: accepted={3}")
    @CsvSource({"true,false,false,true","false,false,false,false","true,true,false,false","true,false,true,false"})
    void reviewEligibilityConditionsIndependentlyPreventSubmission(boolean completed,boolean marked,boolean stored,boolean accepted) {
        String id=booking("mei","wing",completed?BookingStatus.COMPLETED:BookingStatus.CONFIRMED,marked);
        if(stored) {
            var prior=new ReviewEntity();prior.id=UUID.randomUUID().toString();prior.bookingId=id;
            prior.ownerId="mei";prior.sitterId="wing";prior.rating=3;prior.createdAt=Instant.now();rows.saveAndFlush(prior);
        }
        if(accepted) {
            submitReview.execute(owner,id,new ReviewRequest(5,null));
            assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isTrue();
            assertThat(jobs.count()).isEqualTo(1);
        } else {
            assertThatThrownBy(() -> submitReview.execute(owner,id,new ReviewRequest(5,null))).isInstanceOf(ReviewProblem.class);
            assertThat(rows.count()).isEqualTo(stored?1:0);
            assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isEqualTo(marked);
            assertThat(notices.count()).isZero();assertThat(jobs.count()).isZero();
        }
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

    @Autowired org.springframework.jdbc.core.JdbcTemplate testDatabase;
    @jakarta.persistence.PersistenceContext jakarta.persistence.EntityManager testEntityManager;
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

    @Test void preciseFractionalRatingIsRejectedWithoutRounding() throws Exception {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        mvc.perform(post("/api/bookings/{id}/review",id).header(ActorResolver.HEADER,"OWNER:mei")
            .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":1.0000000000000001}"))
            .andExpect(status().isBadRequest());
        assertThat(rows.findByBookingId(id)).isEmpty();
        assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isFalse();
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

    @Test void paginatedReportAndFollowupEndpointsPreservePrivacy() throws Exception {
        var r=submission.submit(owner,report("wing"));
        mvc.perform(get("/api/reports/page").header(ActorResolver.HEADER,"OWNER:mei").param("status","PENDING"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].id").value(r.id()));
        String requestId=UUID.randomUUID().toString();
        mvc.perform(post("/api/reports/{id}/followups",r.id()).header(ActorResolver.HEADER,"OWNER:mei")
            .contentType(MediaType.APPLICATION_JSON).content("{\"clientRequestId\":\""+requestId+"\",\"text\":\"Further facts\",\"evidence\":[]}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.text").value("Further facts"));
        mvc.perform(get("/api/reports/{id}/followups",r.id()).header(ActorResolver.HEADER,"ADMIN:sam"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].id").value(requestId));
        mvc.perform(get("/api/reports/{id}/followups",r.id()).header(ActorResolver.HEADER,"SITTER:wing"))
            .andExpect(status().isForbidden());
        assertThat(jobs.count()).isEqualTo(2); // Follow-up does not create another email.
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
    @ParameterizedTest @NullSource @ValueSource(strings={"","not-a-uuid"})
    void invalidFollowupIdsNeverCreateAnUpdate(String key) {
        var r=submission.submit(owner,report("wing"));
        assertThatThrownBy(() -> followupService.append(owner,r.id(),new FollowupRequest(key,"New facts",List.of())))
            .isInstanceOf(ReviewProblem.class).hasMessageContaining("valid follow-up request ID");
        assertThat(followups.count()).isZero();assertThat(jobs.count()).isEqualTo(2);
    }
    @ParameterizedTest(name="report page size {0}: accepted={1}")
    @CsvSource({"0,false","1,true","100,true","101,false"})
    void reportPageSizeBoundary(int size,boolean accepted) throws Exception {
        mvc.perform(get("/api/reports/page").header(ActorResolver.HEADER,"OWNER:mei").param("size",String.valueOf(size)))
            .andExpect(accepted?status().isOk():status().isBadRequest());
        assertThat(reports.count()).isZero();
    }
}
