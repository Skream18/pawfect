package hk.pawfect.booking.state;

import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingSituation;
import hk.pawfect.booking.BookingState;
import hk.pawfect.booking.BookingStatus;
import hk.pawfect.statemachine.Rule;

import java.util.List;

import static hk.pawfect.booking.BookingGuards.ALWAYS;
import static hk.pawfect.shared.Role.OWNER;
import static hk.pawfect.shared.Role.SITTER;

/** The stay has begun. Nobody can cancel from here; problems go to an admin through a report. */
public final class InProgressState implements BookingState {

    private static final List<Rule<BookingSituation, BookingAction, BookingStatus>> RULES = List.of(
            Rule.to(BookingAction.CHECK_OUT, SITTER, ALWAYS, BookingStatus.COMPLETED),
            Rule.stay(BookingAction.SEND_MESSAGE, OWNER, ALWAYS),
            Rule.stay(BookingAction.SEND_MESSAGE, SITTER, ALWAYS),
            Rule.stay(BookingAction.SEND_PHOTO_UPDATE, SITTER, ALWAYS));

    @Override
    public BookingStatus status() {
        return BookingStatus.IN_PROGRESS;
    }

    @Override
    public List<Rule<BookingSituation, BookingAction, BookingStatus>> rules() {
        return RULES;
    }
}
