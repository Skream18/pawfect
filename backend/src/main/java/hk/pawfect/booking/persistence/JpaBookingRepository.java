package hk.pawfect.booking.persistence;

import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingRepository;
import hk.pawfect.booking.BookingStatus;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
public class JpaBookingRepository implements BookingRepository {

    private static final List<BookingStatus> ACTIVE =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.IN_PROGRESS);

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
        return jpa.findWithTransactions(id).map(mapper::toDomain);
    }

    @Override
    public List<Booking> findAll() {
        return toDomain(jpa.findAllWithTransactions());
    }

    @Override
    public List<Booking> findByOwner(String ownerId) {
        return toDomain(jpa.findByOwnerWithTransactions(ownerId));
    }

    @Override
    public List<Booking> findBySitter(String sitterId) {
        return findBySitters(List.of(sitterId));
    }

    @Override
    public List<Booking> findBySitters(Collection<String> sitterIds) {
        if (sitterIds.isEmpty()) return List.of();
        return toDomain(jpa.findBySittersWithTransactions(sitterIds));
    }

    @Override
    public List<Booking> findActive() {
        return toDomain(jpa.findByStatusesWithTransactions(ACTIVE));
    }

    private List<Booking> toDomain(List<BookingEntity> entities) {
        return entities.stream().map(mapper::toDomain).sorted(Comparator.comparing(Booking::sentAt)).toList();
    }
}
