package hk.pawfect.booking.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface UnavailableDateJpaRepository extends JpaRepository<UnavailableDateEntity, UnavailableDateEntity.Key> {

    List<UnavailableDateEntity> findBySitterIdOrderByDateAsc(String sitterId);

    List<UnavailableDateEntity> findBySitterIdAndDateGreaterThanEqualAndDateLessThanOrderByDateAsc(
            String sitterId, LocalDate from, LocalDate until);
}
