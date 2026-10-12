package hk.pawfect.booking;

import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory store until a database is added. */
@Repository
public class BookingRepository {

    private final Map<String, Booking> bookings = new ConcurrentHashMap<>();

    public Booking save(Booking booking) {
        bookings.put(booking.id(), booking);
        return booking;
    }

    public Optional<Booking> findById(String id) {
        return Optional.ofNullable(bookings.get(id));
    }

    public List<Booking> findAll() {
        return bookings.values().stream().sorted(Comparator.comparing(Booking::sentAt)).toList();
    }

    public List<Booking> findBySitter(String sitterId) {
        return findAll().stream().filter(b -> b.sitterId().equals(sitterId)).toList();
    }
}
