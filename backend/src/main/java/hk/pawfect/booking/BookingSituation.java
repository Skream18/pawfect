package hk.pawfect.booking;

import hk.pawfect.shared.Actor;
import hk.pawfect.statemachine.Situation;

import java.time.Instant;
import java.util.List;

/**
 * @param sitterCalendar the sitter's other bookings; only needed to check ACCEPT for clashing dates
 */
public record BookingSituation(Booking booking, Actor actor, Instant now, List<Booking> sitterCalendar)
        implements Situation {

    @Override
    public boolean actorIsParty() {
        return switch (actor.role()) {
            case OWNER -> actor.userId().equals(booking.ownerId());
            case SITTER -> actor.userId().equals(booking.sitterId());
            case ADMIN -> false;
        };
    }
}
