package hk.pawfect.booking;

import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.SimulatedPaymentGateway;
import hk.pawfect.shared.Actor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static hk.pawfect.booking.BookingFixtures.END;
import static hk.pawfect.booking.BookingFixtures.OWNER;
import static hk.pawfect.booking.BookingFixtures.PRICING;
import static hk.pawfect.booking.BookingFixtures.RATE;
import static hk.pawfect.booking.BookingFixtures.SITTER;
import static hk.pawfect.booking.BookingFixtures.START;
import static hk.pawfect.booking.BookingFixtures.T0;
import static hk.pawfect.booking.BookingFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingServiceTest {

    private BookingRepository repository;
    private UnavailableDateRepository unavailable;
    private BookingService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryBookingRepository();
        unavailable = new InMemoryUnavailableDateRepository();
        service = new BookingService(repository, new SitterCalendar(repository, unavailable),
                new SimulatedPaymentGateway(), PRICING);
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

    @Test
    void theScheduledJobSettlesAChargeLeftInFlightBeforeTheDeadlineCanCancelIt() {
        repository.save(BookingFixtures.chargeInFlight());

        service.applyTimeouts(at(Duration.ofHours(30)));

        Booking booking = repository.findById("bk-1").orElseThrow();
        assertThat(booking.paymentSummary()).isEqualTo(PaymentSummary.PAID);
        assertThat(booking.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void payingSettlesTheChargeStraightAway() {
        repository.save(BookingFixtures.confirmed());

        Booking paid = service.act("bk-1", OWNER, BookingAction.PAY, PaymentMethod.CARD, at(Duration.ofHours(2)));

        assertThat(paid.paymentSummary()).isEqualTo(PaymentSummary.PAID);
    }

    @Test
    void requestsForBlockedNightsNameTheFirstAndLastBlockedNight() {
        unavailable.add("wing", START.plusDays(1));
        unavailable.add("wing", START.plusDays(2));

        assertThatThrownBy(() -> service.request(OWNER, "wing", "Bao", START, END, RATE, T0))
                .isInstanceOfSatisfying(SitterUnavailableException.class, e -> {
                    assertThat(e.from()).isEqualTo(START.plusDays(1));
                    assertThat(e.to()).isEqualTo(START.plusDays(2));
                });
    }

    @Test
    void requestsForNightsAlreadyBookedAreRefusedButTheCheckoutDayIsFree() {
        repository.save(BookingFixtures.confirmed());

        assertThatThrownBy(() -> service.request(Actor.owner("kit"), "wing", "Luna", END.minusDays(1), END.plusDays(2), RATE, T0))
                .isInstanceOf(SitterUnavailableException.class);
        assertThat(service.request(Actor.owner("kit"), "wing", "Luna", END, END.plusDays(2), RATE, T0).status())
                .isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void sittersCannotBlockANightThatIsBooked() {
        repository.save(BookingFixtures.confirmed());
        SitterCalendar calendar = new SitterCalendar(repository, unavailable);

        assertThatThrownBy(() -> calendar.setUnavailable(SITTER, START, true, T0)).isInstanceOf(IllegalStateException.class);
        assertThat(calendar.setUnavailable(SITTER, END, true, T0)).containsExactly(END);
    }
}
