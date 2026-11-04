package hk.pawfect.booking.state;

import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingContext;
import hk.pawfect.booking.BookingSituation;
import hk.pawfect.booking.BookingState;
import hk.pawfect.booking.BookingStatus;
import hk.pawfect.statemachine.Rule;

import java.time.Instant;
import java.util.List;

import static hk.pawfect.booking.BookingGuards.NO_REVIEW_YET;
import static hk.pawfect.shared.Role.OWNER;

public final class CompletedState implements BookingState {

    private static final List<Rule<BookingSituation, BookingAction, BookingStatus>> RULES = List.of(
            Rule.stay(BookingAction.LEAVE_REVIEW, OWNER, NO_REVIEW_YET));

    @Override
    public BookingStatus status() {
        return BookingStatus.COMPLETED;
    }

    @Override
    public List<Rule<BookingSituation, BookingAction, BookingStatus>> rules() {
        return RULES;
    }

    /** Pays the sitter. The owner's review prompt is the LEAVE_REVIEW rule above. */
    @Override
    public void onEntered(BookingContext ctx, Instant now, boolean bySystem) {
        ctx.disbursePayout(now, bySystem);
    }
}
