package hk.pawfect.booking.state;

import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingContext;
import hk.pawfect.booking.BookingSituation;
import hk.pawfect.booking.BookingState;
import hk.pawfect.booking.BookingStatus;
import hk.pawfect.booking.CancellationReason;
import hk.pawfect.booking.DeclineReason;
import hk.pawfect.shared.Actor;
import hk.pawfect.statemachine.Rule;

import java.time.Instant;
import java.util.List;

import static hk.pawfect.booking.BookingGuards.ALWAYS;
import static hk.pawfect.booking.BookingGuards.BEFORE_REPLY_DEADLINE;
import static hk.pawfect.booking.BookingGuards.NO_CALENDAR_CLASH;
import static hk.pawfect.shared.Role.OWNER;
import static hk.pawfect.shared.Role.SITTER;

/** Awaiting the sitter's reply. Expires at the reply deadline. */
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

    @Override
    public boolean applyTimeout(BookingContext ctx, Instant now) {
        if (now.isBefore(ctx.replyDeadline())) return false;
        ctx.enter(BookingStatus.EXPIRED, now, true);
        return true;
    }

    @Override
    public boolean declineBecauseDatesTaken(BookingContext ctx) {
        ctx.moveTo(BookingStatus.DECLINED);
        ctx.recordDeclineReason(DeclineReason.DATES_UNAVAILABLE);
        return true;
    }

    @Override
    public void onCancelled(BookingContext ctx, Actor actor) {
        ctx.recordCancellationReason(CancellationReason.OWNER_WITHDREW);
    }
}
