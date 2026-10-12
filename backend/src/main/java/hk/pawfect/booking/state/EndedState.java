package hk.pawfect.booking.state;

import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingSituation;
import hk.pawfect.booking.BookingState;
import hk.pawfect.booking.BookingStatus;
import hk.pawfect.statemachine.Rule;

import java.util.List;

/** Declined, Expired and Cancelled: nothing more can happen, and chat is read-only. */
public record EndedState(BookingStatus status) implements BookingState {

    public EndedState {
        if (!status.isTerminal() || status == BookingStatus.COMPLETED) {
            throw new IllegalArgumentException(status + " is not an ended state");
        }
    }

    @Override
    public List<Rule<BookingSituation, BookingAction, BookingStatus>> rules() {
        return List.of();
    }
}
