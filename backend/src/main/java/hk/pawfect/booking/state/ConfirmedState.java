package hk.pawfect.booking.state;

import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingContext;
import hk.pawfect.booking.BookingSituation;
import hk.pawfect.booking.BookingState;
import hk.pawfect.booking.BookingStatus;
import hk.pawfect.booking.CancellationReason;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Role;
import hk.pawfect.statemachine.Rule;

import java.time.Instant;
import java.util.List;

import static hk.pawfect.booking.BookingGuards.ALWAYS;
import static hk.pawfect.booking.BookingGuards.BEFORE_PAYMENT_DEADLINE;
import static hk.pawfect.booking.BookingGuards.NO_CHARGE_IN_FLIGHT;
import static hk.pawfect.booking.BookingGuards.NO_OPEN_OR_SUCCEEDED_CHARGE;
import static hk.pawfect.booking.BookingGuards.PAID;
import static hk.pawfect.booking.BookingGuards.STAY_HAS_STARTED;
import static hk.pawfect.shared.Role.OWNER;
import static hk.pawfect.shared.Role.SITTER;

/**
 * Accepted and holding the sitter's dates; may still be unpaid. An unpaid booking is cancelled at the payment
 * deadline by {@link #applyTimeout}. Cancelling waits while a charge is in flight, so a charge can't
 * succeed after its booking is gone.
 */
public final class ConfirmedState implements BookingState {

    private static final List<Rule<BookingSituation, BookingAction, BookingStatus>> RULES = List.of(
            Rule.stay(BookingAction.PAY, OWNER, NO_OPEN_OR_SUCCEEDED_CHARGE.and(BEFORE_PAYMENT_DEADLINE)),
            Rule.to(BookingAction.CHECK_IN, SITTER, PAID.and(STAY_HAS_STARTED), BookingStatus.IN_PROGRESS),
            Rule.to(BookingAction.CANCEL, OWNER, NO_CHARGE_IN_FLIGHT, BookingStatus.CANCELLED),
            Rule.to(BookingAction.CANCEL, SITTER, NO_CHARGE_IN_FLIGHT, BookingStatus.CANCELLED),
            Rule.stay(BookingAction.SEND_MESSAGE, OWNER, ALWAYS),
            Rule.stay(BookingAction.SEND_MESSAGE, SITTER, ALWAYS));

    @Override
    public BookingStatus status() {
        return BookingStatus.CONFIRMED;
    }

    @Override
    public List<Rule<BookingSituation, BookingAction, BookingStatus>> rules() {
        return RULES;
    }

    @Override
    public void onEntered(BookingContext ctx, Instant now, boolean bySystem) {
        ctx.openPaymentWindow(now);
    }

    @Override
    public boolean applyTimeout(BookingContext ctx, Instant now) {
        if (now.isBefore(ctx.paymentDeadline()) || ctx.hasSucceededCharge() || ctx.hasChargeInFlight()) return false;
        ctx.enter(BookingStatus.CANCELLED, now, true);
        ctx.recordCancellationReason(CancellationReason.PAYMENT_NOT_COMPLETED);
        return true;
    }

    @Override
    public void onCancelled(BookingContext ctx, Actor actor) {
        ctx.recordCancellationReason(actor.role() == Role.OWNER
                ? CancellationReason.OWNER_CANCELLED
                : CancellationReason.SITTER_CANCELLED);
    }
}
