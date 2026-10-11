package hk.pawfect.booking.state;

import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingSituation;
import hk.pawfect.booking.BookingState;
import hk.pawfect.booking.BookingStatus;
import hk.pawfect.statemachine.Rule;

import java.util.List;

import static hk.pawfect.booking.BookingGuards.ALWAYS;
import static hk.pawfect.booking.BookingGuards.BEFORE_REPLY_DEADLINE;
import static hk.pawfect.booking.BookingGuards.NO_CALENDAR_CLASH;
import static hk.pawfect.shared.Role.OWNER;
import static hk.pawfect.shared.Role.SITTER;

/** Awaiting the sitter's reply. Expiry at the reply deadline is handled by {@code Booking.applyTimeouts}. */
public final class PendingState implements BookingState {

    private static final List<Rule<BookingSituation, BookingAction, BookingStatus>> RULES = List.of(
            Rule.to(BookingAction.ACCEPT, SITTER, BEFORE_REPLY_DEADLINE.and(NO_CALENDAR_CLASH), BookingStatus.CONFIRMED),
            Rule.to(BookingAction.DECLINE, SITTER, BEFORE_REPLY_DEADLINE, BookingStatus.DECLINED),
            Rule.to(BookingAction.CANCEL, OWNER, ALWAYS, BookingStatus.CANCELLED),
            Rule.stay(BookingAction.SEND_MESSAGE, OWNER, ALWAYS),
            Rule.stay(BookingAction.SEND_MESSAGE, SITTER, ALWAYS));

    @Override
    public BookingStatus status() {
        return BookingStatus.PENDING;
    }

    @Override
    public List<Rule<BookingSituation, BookingAction, BookingStatus>> rules() {
        return RULES;
    }
}
