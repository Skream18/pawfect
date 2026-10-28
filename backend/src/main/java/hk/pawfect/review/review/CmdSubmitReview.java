package hk.pawfect.review.review;
@org.springframework.stereotype.Component
public class CmdSubmitReview {
    private final ReviewService service;
    public CmdSubmitReview(ReviewService service) { this.service=service; }
    public hk.pawfect.booking.Booking execute(hk.pawfect.shared.Actor actor, String bookingId, ReviewViews.ReviewRequest input) { return service.submit(actor,bookingId,input); }
}
