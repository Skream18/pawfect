package hk.pawfect.booking;

import hk.pawfect.shared.Actor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Moves that involve more than one booking: the sitter's calendar on accept, and deadlines across all bookings. */
@Service
public class BookingService {

    private final BookingRepository repository;

    public BookingService(BookingRepository repository) {
        this.repository = repository;
    }

    /** Respond to Booking Request (report §3.3.3): accepting declines any overlapping requests to the same sitter. */
    public List<Booking> accept(Booking booking, Actor sitter, Instant now) {
        List<Booking> calendar = calendarFor(booking);
        booking.accept(sitter, now, calendar);
        repository.save(booking);

        List<Booking> declined = new ArrayList<>();
        for (Booking other : calendar) {
            if (!other.id().equals(booking.id()) && other.overlaps(booking) && other.declineBecauseDatesTaken()) {
                repository.save(other);
                declined.add(other);
            }
        }
        return declined;
    }

    public List<Booking> applyTimeouts(Instant now) {
        return repository.findAll().stream().filter(b -> b.applyTimeouts(now)).toList();
    }

    public List<Booking> calendarFor(Booking booking) {
        return repository.findBySitter(booking.sitterId());
    }

    public List<Booking> visibleTo(Actor actor) {
        return repository.findAll().stream().filter(b -> visibleTo(b, actor)).toList();
    }

    /** Whether {@code actor} is a party to (or admin over) this booking. Compares by id, not object identity. */
    public boolean visibleTo(Booking booking, Actor actor) {
        return switch (actor.role()) {
            case OWNER -> booking.ownerId().equals(actor.userId());
            case SITTER -> booking.sitterId().equals(actor.userId());
            case ADMIN -> true;
        };
    }
}
