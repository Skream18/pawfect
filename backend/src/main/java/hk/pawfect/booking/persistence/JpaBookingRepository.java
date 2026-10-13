package hk.pawfect.booking.persistence;

import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingRepository;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
public class JpaBookingRepository implements BookingRepository {

    private final BookingJpaRepository jpa;
    private final BookingMapper mapper;

    public JpaBookingRepository(BookingJpaRepository jpa, BookingMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Booking save(Booking booking) {
        jpa.save(mapper.toEntity(booking));
        return booking;
    }

    @Override
    public Optional<Booking> findById(String id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Booking> findAll() {
        return jpa.findAll().stream().map(mapper::toDomain).sorted(Comparator.comparing(Booking::sentAt)).toList();
    }

    @Override
    public List<Booking> findBySitter(String sitterId) {
        return jpa.findBySitterId(sitterId).stream().map(mapper::toDomain)
                .sorted(Comparator.comparing(Booking::sentAt)).toList();
    }
}
