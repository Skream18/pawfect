package hk.pawfect.booking;

import hk.pawfect.shared.Actor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static hk.pawfect.booking.BookingFixtures.END;
import static hk.pawfect.booking.BookingFixtures.PRICING;
import static hk.pawfect.booking.BookingFixtures.RATE;
import static hk.pawfect.booking.BookingFixtures.SITTER;
import static hk.pawfect.booking.BookingFixtures.START;
import static hk.pawfect.booking.BookingFixtures.T0;
import static hk.pawfect.booking.BookingFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;

class BookingServiceTest {

    private BookingRepository repository;
    private BookingService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryBookingRepository();
        service = new BookingService(repository);
    }

    @Test
    void acceptingDeclinesOverlappingRequestsToTheSameSitterOnly() {
        Booking accepted = repository.save(BookingFixtures.pending());
        Booking overlapping = repository.save(Booking.request("bk-overlap", "kit", "wing", "Luna",
                START.plusDays(2), END.plusDays(1), RATE, PRICING, T0));
        Booking adjacent = repository.save(Booking.request("bk-adjacent", "kit", "wing", "Luna",
                END, END.plusDays(3), RATE, PRICING, T0));
        Booking otherSitter = repository.save(Booking.request("bk-other-sitter", "kit", "daniel", "Luna",
                START, END, RATE, PRICING, T0));

        List<Booking> declined = service.accept(accepted, SITTER, at(Duration.ofHours(1)));

        assertThat(declined).containsExactly(overlapping);
        assertThat(overlapping.status()).isEqualTo(BookingStatus.DECLINED);
        assertThat(overlapping.declineReason()).isEqualTo(DeclineReason.DATES_UNAVAILABLE);
        assertThat(adjacent.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(otherSitter.status()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void timeoutsApplyAcrossAllBookings() {
        Booking unanswered = repository.save(BookingFixtures.pending());
        Booking unpaid = repository.save(Booking.request("bk-unpaid", "kit", "daniel", "Luna",
                START, END, RATE, PRICING, T0));
        unpaid.accept(Actor.sitter("daniel"), at(Duration.ofHours(1)), List.of());

        List<Booking> changed = service.applyTimeouts(at(Duration.ofHours(30)));

        assertThat(changed).containsExactlyInAnyOrder(unanswered, unpaid);
        assertThat(unanswered.status()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(unpaid.status()).isEqualTo(BookingStatus.CANCELLED);
    }
}
