package hk.pawfect.booking;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Production is backed by Supabase Postgres ({@code hk.pawfect.booking.persistence.JpaBookingRepository}). */
public interface BookingRepository {

    Booking save(Booking booking);

    Optional<Booking> findById(String id);

    List<Booking> findAll();

    List<Booking> findByOwner(String ownerId);

    List<Booking> findBySitter(String sitterId);

    List<Booking> findBySitters(Collection<String> sitterIds);

    /** Bookings a deadline can still move: pending, confirmed and in progress. */
    List<Booking> findActive();
}
