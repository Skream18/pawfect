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
class ReviewSubmissionTest extends ReviewIntegrationSupport {
    @Test void reviewPersistsWithTheBookingAndCannotBeEditedOrRepeated() {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);submitReview.execute(owner,id,new ReviewRequest(5," Good care. "));
        assertThat(reviews.forBooking(sitter,id).review().comment()).isEqualTo("Good care.");
        assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isTrue();
        assertThatThrownBy(() -> reviews.submit(owner,id,new ReviewRequest(4,null))).isInstanceOf(ReviewProblem.class);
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

    @Test void concurrentReviewsOnlyCommitOnce() throws Exception {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var tasks=List.<Callable<Boolean>>of(() -> attempt(id),() -> attempt(id));
            var result=pool.invokeAll(tasks);assertThat(result.get(0).get() ^ result.get(1).get()).isTrue();
        }
        assertThat(rows.findByBookingId(id)).isPresent();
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

    @Test void preciseFractionalRatingIsRejectedWithoutRounding() throws Exception {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        mvc.perform(post("/api/bookings/{id}/review",id).header(ActorResolver.HEADER,"OWNER:mei")
            .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":1.0000000000000001}"))
            .andExpect(status().isBadRequest());
        assertThat(rows.findByBookingId(id)).isEmpty();
        assertThat(bookings.findById(id).orElseThrow().reviewLeft()).isFalse();
    }
}
