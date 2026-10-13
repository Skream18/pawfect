package hk.pawfect.booking;

import java.util.List;
import java.util.Optional;

/** Production is backed by Supabase Postgres ({@code hk.pawfect.booking.persistence.JpaBookingRepository}). */
public interface BookingRepository {

    Booking save(Booking booking);

    Optional<Booking> findById(String id);

    List<Booking> findAll();

    List<Booking> findBySitter(String sitterId);
}
