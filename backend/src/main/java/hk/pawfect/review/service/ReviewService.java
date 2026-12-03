package hk.pawfect.review.service;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.api.ReviewViews;
import hk.pawfect.review.persistence.ReviewEntity;
import hk.pawfect.review.persistence.ReviewRepository;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.notification.NotificationService;

import hk.pawfect.booking.*;
import hk.pawfect.booking.persistence.BookingJpaRepository;
import hk.pawfect.shared.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.*;
import static hk.pawfect.review.api.ReviewViews.*;
@Service
public class ReviewService {
    private final ReviewRepository reviews; private final BookingService bookings; private final BookingJpaRepository bookingRows;
    private final NotificationService notifications;
    private final AccountDirectory directory; private final AccountStatus status; private final Clock clock;
    public ReviewService(ReviewRepository reviews,BookingService bookings,BookingJpaRepository bookingRows,AccountDirectory directory,AccountStatus status,Clock clock,NotificationService notifications) {
        this.notifications=notifications;this.reviews=reviews;this.bookings=bookings;this.bookingRows=bookingRows;this.directory=directory;this.status=status;this.clock=clock;
    }
    @Transactional
    public Booking submit(Actor actor,String id,ReviewRequest input) {
        status.requireActive(actor);
        if(input==null || input.rating()==null || (input.rating() instanceof java.math.BigDecimal precise && precise.stripTrailingZeros().scale()>0) || input.rating().doubleValue()<1 || input.rating().doubleValue()>5 || input.rating().doubleValue()!=Math.rint(input.rating().doubleValue()) || (input.comment()!=null && input.comment().length()>3000)) throw ReviewProblem.bad("Choose 1 to 5 stars and a comment of at most 3,000 characters.");
        bookingRows.lockReviewBooking(id).orElseThrow(() -> ReviewProblem.missing("Booking not found."));
        Booking booking=bookings.find(id,actor);
        if(actor.role()!=Role.OWNER || !booking.ownerId().equals(actor.userId())) throw ReviewProblem.forbidden("Only this booking's owner can review it.");
        if(booking.status()!=BookingStatus.COMPLETED || booking.reviewLeft() || reviews.findByBookingId(id).isPresent()) throw ReviewProblem.conflict("Reviews require a completed, unreviewed booking.");
        ReviewEntity entity=new ReviewEntity();entity.id=UUID.randomUUID().toString();entity.bookingId=id;entity.ownerId=actor.userId();entity.sitterId=booking.sitterId();
        entity.rating=input.rating().intValue();entity.comment=input.comment()==null ? null : input.comment().trim();entity.createdAt=clock.instant();
        reviews.saveAndFlush(entity);
        Booking updated=bookings.act(id,actor,BookingAction.LEAVE_REVIEW,null,clock.instant());
        notifications.review(entity);
        return updated;
    }
    public BookingReview forBooking(Actor actor,String id) {
        status.requireActive(actor);var booking=bookings.find(id,actor);
        return new BookingReview(reviews.findByBookingId(id).map(this::view).orElse(null),booking.reviewLeft());
    }
    public Summary summary(String sitter) {
        var visible=reviews.findBySitterIdAndRemovedAtIsNullOrderByCreatedAtDesc(sitter);
        Double average=visible.size()<3 ? null : Math.round(visible.stream().mapToInt(r -> r.rating).average().orElse(0)*10)/10.0;
        var owners=directory.find(visible.stream().map(r -> r.ownerId).toList());
        return new Summary(sitter,visible.size(),average,status.suspended(sitter),visible.stream().map(r -> view(r,owners.get(r.ownerId).name())).toList());
    }
    public ReviewView view(ReviewEntity r) {
        return view(r,directory.find(r.ownerId).name());
    }
    private ReviewView view(ReviewEntity r,String ownerName) {
        return new ReviewView(r.id,r.bookingId,r.sitterId,ownerName,r.rating,r.removedAt==null ? r.comment : null,r.createdAt,r.removedAt);
    }
}
