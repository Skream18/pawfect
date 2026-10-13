package hk.pawfect.booking.persistence;

import hk.pawfect.booking.UnavailableDateRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class JpaUnavailableDateRepository implements UnavailableDateRepository {

    private final UnavailableDateJpaRepository jpa;

    public JpaUnavailableDateRepository(UnavailableDateJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<LocalDate> findBySitter(String sitterId) {
        return jpa.findBySitterIdOrderByDateAsc(sitterId).stream().map(UnavailableDateEntity::getDate).toList();
    }

    @Override
    public List<LocalDate> findBySitterBetween(String sitterId, LocalDate from, LocalDate until) {
        return jpa.findBySitterIdAndDateGreaterThanEqualAndDateLessThanOrderByDateAsc(sitterId, from, until).stream()
                .map(UnavailableDateEntity::getDate)
                .toList();
    }

    @Override
    public void add(String sitterId, LocalDate date) {
        jpa.save(new UnavailableDateEntity(sitterId, date));
    }

    @Override
    public void remove(String sitterId, LocalDate date) {
        jpa.deleteById(new UnavailableDateEntity.Key(sitterId, date));
    }
}
