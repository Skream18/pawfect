package hk.pawfect.booking.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookingJpaRepository extends JpaRepository<BookingEntity, String> {

    List<BookingEntity> findBySitterId(String sitterId);
}
