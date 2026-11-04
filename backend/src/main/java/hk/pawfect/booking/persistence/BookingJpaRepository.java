package hk.pawfect.booking.persistence;

import hk.pawfect.booking.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

// Every query fetches the transactions in the same round trip. The database is remote, so one query per
// booking (Hibernate's default for a collection) made a list of seven bookings take seconds.
public interface BookingJpaRepository extends JpaRepository<BookingEntity, String> {
    @Query("select count(b)>0 from BookingEntity b where (b.ownerId=:first and b.sitterId=:second) or (b.ownerId=:second and b.sitterId=:first)")
    boolean sharesBooking(String first,String second);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from BookingEntity b where b.id = :id")
    Optional<BookingEntity> lockReviewBooking(String id);


    @Query("select distinct b from BookingEntity b left join fetch b.transactions where b.id = :id")
    Optional<BookingEntity> findWithTransactions(String id);

    @Query("select distinct b from BookingEntity b left join fetch b.transactions")
    List<BookingEntity> findAllWithTransactions();

    @Query("select distinct b from BookingEntity b left join fetch b.transactions where b.ownerId = :ownerId")
    List<BookingEntity> findByOwnerWithTransactions(String ownerId);

    @Query("select distinct b from BookingEntity b left join fetch b.transactions where b.sitterId in :sitterIds")
    List<BookingEntity> findBySittersWithTransactions(Collection<String> sitterIds);

    @Query("select distinct b from BookingEntity b left join fetch b.transactions where b.status in :statuses")
    List<BookingEntity> findByStatusesWithTransactions(Collection<BookingStatus> statuses);
}
