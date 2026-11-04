package hk.pawfect.booking.state;

import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingContext;
import hk.pawfect.booking.BookingSituation;
import hk.pawfect.booking.BookingState;
import hk.pawfect.booking.BookingStatus;
import hk.pawfect.statemachine.Rule;

import java.time.Instant;
import java.util.List;

/** Cancelled: nothing more can happen, chat is read-only, and a paid booking is refunded on entry. */
public final class CancelledState implements BookingState {

    @Override
    public BookingStatus status() {
        return BookingStatus.CANCELLED;
    }

    @Override
    public List<Rule<BookingSituation, BookingAction, BookingStatus>> rules() {
        return List.of();
    }

    /** The cancellation policy: whatever the owner paid goes back to them. */
    @Override
    public void onEntered(BookingContext ctx, Instant now, boolean bySystem) {
        ctx.refundIfPaid(now);
    }
}
