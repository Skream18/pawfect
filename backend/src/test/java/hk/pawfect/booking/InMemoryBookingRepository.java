package hk.pawfect.booking;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** A same-object-identity fake for unit tests that don't need a real database. */
public class InMemoryBookingRepository implements BookingRepository {

    private final Map<String, Booking> bookings = new ConcurrentHashMap<>();

    @Override
    public Booking save(Booking booking) {
        bookings.put(booking.id(), booking);
        return booking;
    }

    @Override
    public Optional<Booking> findById(String id) {
        return Optional.ofNullable(bookings.get(id));
    }

    @Override
    public List<Booking> findAll() {
        return bookings.values().stream().sorted(Comparator.comparing(Booking::sentAt)).toList();
    }

    @Override
    public List<Booking> findByOwner(String ownerId) {
        return findAll().stream().filter(b -> b.ownerId().equals(ownerId)).toList();
    }

    @Override
    public List<Booking> findBySitter(String sitterId) {
        return findAll().stream().filter(b -> b.sitterId().equals(sitterId)).toList();
    }

    @Override
    public List<Booking> findBySitters(Collection<String> sitterIds) {
        return findAll().stream().filter(b -> sitterIds.contains(b.sitterId())).toList();
    }

    @Override
    public List<Booking> findActive() {
        return findAll().stream().filter(b -> !b.status().isTerminal()).toList();
    }
}
