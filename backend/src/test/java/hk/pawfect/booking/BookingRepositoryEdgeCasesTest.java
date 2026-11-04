package hk.pawfect.booking;

import hk.pawfect.booking.persistence.BookingMapper;
import hk.pawfect.booking.persistence.JpaBookingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Repository edge cases that the round-trip test does not touch, against the real Hibernate/H2 mapping. */
@DataJpaTest
@ActiveProfiles("test")
@Import({BookingMapper.class, JpaBookingRepository.class})
class BookingRepositoryEdgeCasesTest {

    @Autowired
    private BookingRepository repository;

    @Test
    void askingForNoSittersReturnsNothingWithoutQuerying() {
        assertThat(repository.findBySitters(Set.of())).isEmpty();
    }

    @Test
    void bookingsAreFoundByTheirSittersAndOwners() {
        repository.save(BookingFixtures.pending());

        assertThat(repository.findBySitters(Set.of("wing"))).extracting(Booking::id).containsExactly("bk-1");
        assertThat(repository.findBySitters(Set.of("daniel"))).isEmpty();
        assertThat(repository.findByOwner("mei")).extracting(Booking::id).containsExactly("bk-1");
        assertThat(repository.findByOwner("kit")).isEqualTo(List.of());
    }
}
