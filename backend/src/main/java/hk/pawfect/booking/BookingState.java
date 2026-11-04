package hk.pawfect.booking;

import hk.pawfect.shared.Actor;
import hk.pawfect.statemachine.Rule;

import java.time.Instant;
import java.util.List;

/**
 * State Pattern (report §4.3.5 A): each status is a class that declares the moves allowed from it and owns the
 * behaviour that differs between statuses. {@link Booking} is the context and just delegates here.
 */
public interface BookingState {

    BookingStatus status();

    List<Rule<BookingSituation, BookingAction, BookingStatus>> rules();

    default String statusName() {
        return status().name();
    }

    default boolean isTerminal() {
        return status().isTerminal();
    }

    /** Whether a booking in this state holds its dates on the sitter's calendar. */
    default boolean holdsDates() {
        return status().holdsDates();
    }

    /** Runs once when a booking arrives in this state. {@code bySystem}: a deadline moved it, not a person. */
    default void onEntered(BookingContext ctx, Instant now, boolean bySystem) {
    }

    /** Applies the deadline that belongs to this state, if it has passed. Returns true if the booking changed. */
    default boolean applyTimeout(BookingContext ctx, Instant now) {
        return false;
    }

    /** The sitter accepted another booking for overlapping dates. Only a pending request gives way. */
    default boolean declineBecauseDatesTaken(BookingContext ctx) {
        return false;
    }

    /** Records why the booking was cancelled, after a person's CANCEL took it out of this state. */
    default void onCancelled(BookingContext ctx, Actor actor) {
    }
}
