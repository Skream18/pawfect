package hk.pawfect.review.command;
import hk.pawfect.review.api.ReviewViews;
import hk.pawfect.review.service.ReviewService;
@org.springframework.stereotype.Component
public class CmdSubmitReview {
    private final ReviewService service;
    public CmdSubmitReview(ReviewService service) { this.service=service; }
    public hk.pawfect.booking.Booking execute(hk.pawfect.shared.Actor actor, String bookingId, ReviewViews.ReviewRequest input) { return service.submit(actor,bookingId,input); }
}
