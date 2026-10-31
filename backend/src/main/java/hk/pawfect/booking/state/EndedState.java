package hk.pawfect.booking.state;

import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingSituation;
import hk.pawfect.booking.BookingState;
import hk.pawfect.booking.BookingStatus;
import hk.pawfect.statemachine.Rule;

import java.util.List;

/** Declined and Expired: nothing more can happen, and chat is read-only. (Cancelled has its own state.) */
public record EndedState(BookingStatus status) implements BookingState {

    public EndedState {
        if (status != BookingStatus.DECLINED && status != BookingStatus.EXPIRED) {
            throw new IllegalArgumentException(status + " is not an ended state");
        }
    }

    @Override
    public List<Rule<BookingSituation, BookingAction, BookingStatus>> rules() {
        return List.of();
    }
}
