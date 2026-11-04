package hk.pawfect.booking;

import hk.pawfect.booking.persistence.UnavailableDateEntity;
import hk.pawfect.booking.state.EndedState;
import hk.pawfect.payment.FailureReason;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.SimulatedPaymentGateway;
import hk.pawfect.payment.Transaction;
import hk.pawfect.payment.TransactionKind;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static hk.pawfect.booking.BookingFixtures.ADMIN;
import static hk.pawfect.booking.BookingFixtures.END;
import static hk.pawfect.booking.BookingFixtures.OTHER_OWNER;
import static hk.pawfect.booking.BookingFixtures.OTHER_SITTER;
import static hk.pawfect.booking.BookingFixtures.OWNER;
import static hk.pawfect.booking.BookingFixtures.PRICING;
import static hk.pawfect.booking.BookingFixtures.RATE;
import static hk.pawfect.booking.BookingFixtures.SITTER;
import static hk.pawfect.booking.BookingFixtures.START;
import static hk.pawfect.booking.BookingFixtures.T0;
import static hk.pawfect.booking.BookingFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The error paths and edge cases the happy-path tests do not reach: input validation, who can see what,
 * the calendar's date arithmetic, refund summaries and value equality. Written against the JaCoCo report.
 */
class BookingBranchCoverageTest {

    private BookingRepository repository;
    private UnavailableDateRepository unavailable;
    private SitterCalendar calendar;
    private BookingService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryBookingRepository();
        unavailable = new InMemoryUnavailableDateRepository();
        calendar = new SitterCalendar(repository, unavailable);
        service = new BookingService(repository, calendar, new SimulatedPaymentGateway(), PRICING);
    }

    // --- BookingService.request: every validation ---------------------------------------------------------

    private Booking request(Actor who, String pets, LocalDate start, LocalDate end, Money rate) {
        return service.request(who, "wing", pets, start, end, rate, T0);
    }

    @Test
    void onlyOwnersCanSendRequests() {
        assertThatThrownBy(() -> request(SITTER, "Bao", START, END, RATE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Only pet owners");
        assertThatThrownBy(() -> request(ADMIN, "Bao", START, END, RATE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void petsMustBeNamed() {
        assertThatThrownBy(() -> request(OWNER, null, START, END, RATE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("pets");
        assertThatThrownBy(() -> request(OWNER, "   ", START, END, RATE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("pets");
    }

    @Test
    void datesMustBePresentOrderedAndInTheFuture() {
        assertThatThrownBy(() -> request(OWNER, "Bao", null, END, RATE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("start and end");
        assertThatThrownBy(() -> request(OWNER, "Bao", START, null, RATE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("start and end");
        assertThatThrownBy(() -> request(OWNER, "Bao", START, START, RATE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("after the start");
        assertThatThrownBy(() -> request(OWNER, "Bao", END, START, RATE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("after the start");
        LocalDate today = LocalDate.of(2026, 11, 1);
        assertThatThrownBy(() -> request(OWNER, "Bao", today, today.plusDays(2), RATE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("tomorrow");
    }

    @Test
    void nightlyRateMustBeWithinTheAllowedRange() {
        assertThatThrownBy(() -> request(OWNER, "Bao", START, END, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> request(OWNER, "Bao", START, END, Money.hkd(BookingService.MIN_RATE_MINOR - 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> request(OWNER, "Bao", START, END, Money.hkd(BookingService.MAX_RATE_MINOR + 1)))
                .isInstanceOf(IllegalArgumentException.class);
        // The boundaries themselves are fine.
        assertThat(request(OWNER, "Bao", START, END, Money.hkd(BookingService.MIN_RATE_MINOR))).isNotNull();
        assertThat(request(OWNER, "Bao", START.plusDays(10), END.plusDays(10),
                Money.hkd(BookingService.MAX_RATE_MINOR))).isNotNull();
    }

    @Test
    void aStayMustBeAtLeastOneNightAtTheDomainLevelToo() {
        assertThatThrownBy(() -> Booking.request("bk-x", "mei", "wing", "Bao", START, START, RATE, PRICING, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("one night");
    }

    // --- BookingService.act / visibility / timeouts / accept --------------------------------------------

    @Test
    void payingNeedsAPaymentMethod() {
        Booking confirmed = repository.save(BookingFixtures.confirmed());

        assertThatThrownBy(() -> service.act(confirmed.id(), OWNER, BookingAction.PAY, null, at(Duration.ofHours(2))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("payment method");
    }

    @Test
    void eachRoleSeesOnlyItsOwnBookingsAndAdminsSeeAll() {
        repository.save(BookingFixtures.pending());
        repository.save(Booking.request("bk-2", "kit", "daniel", "Luna", START, END, RATE, PRICING, T0));

        assertThat(service.visibleTo(OWNER)).extracting(Booking::id).containsExactly("bk-1");
        assertThat(service.visibleTo(OTHER_OWNER)).extracting(Booking::id).containsExactly("bk-2");
        assertThat(service.visibleTo(SITTER)).extracting(Booking::id).containsExactly("bk-1");
        assertThat(service.visibleTo(OTHER_SITTER)).extracting(Booking::id).containsExactly("bk-2");
        assertThat(service.visibleTo(ADMIN)).extracting(Booking::id).containsExactlyInAnyOrder("bk-1", "bk-2");
    }

    @Test
    void aBookingIsHiddenFromPeopleWhoAreNotPartiesToIt() {
        Booking booking = repository.save(BookingFixtures.pending());

        assertThat(service.visibleTo(booking, OWNER)).isTrue();
        assertThat(service.visibleTo(booking, SITTER)).isTrue();
        assertThat(service.visibleTo(booking, ADMIN)).isTrue();
        assertThat(service.visibleTo(booking, OTHER_OWNER)).isFalse();
        assertThat(service.visibleTo(booking, OTHER_SITTER)).isFalse();
        assertThatThrownBy(() -> service.find("bk-1", OTHER_OWNER)).isInstanceOf(BookingNotFoundException.class);
    }

    @Test
    void timeoutsDoNothingWhenNothingIsDueAndLeaveUnrelatedBookingsAlone() {
        repository.save(BookingFixtures.pending());
        repository.save(Booking.request("bk-9", "kit", "daniel", "Luna", START, END, RATE, PRICING, T0));

        assertThat(service.applyTimeouts(at(Duration.ofHours(1)))).isEmpty();
    }

    @Test
    void acceptingLeavesNonOverlappingAndAlreadyClosedRequestsAlone() {
        Booking accepted = repository.save(BookingFixtures.pending());
        Booking closed = repository.save(Booking.request("bk-closed", "kit", "wing", "Luna",
                START, END, RATE, PRICING, T0));
        closed.decline(SITTER, at(Duration.ofMinutes(30)));
        repository.save(closed);

        List<Booking> declined = service.accept(accepted, SITTER, at(Duration.ofHours(1)));

        assertThat(declined).isEmpty();
        assertThat(closed.declineReason()).isNotEqualTo(DeclineReason.DATES_UNAVAILABLE);
    }

    @Test
    void calendarsForNoBookingsIsEmpty() {
        assertThat(service.calendarsFor(List.of())).isEmpty();
    }

    // --- SitterCalendar -----------------------------------------------------------------------------------

    @Test
    void onlySittersHaveACalendar() {
        assertThatThrownBy(() -> calendar.unavailableDates(OWNER)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calendar.setUnavailable(OWNER, START, true, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Only sitters");
    }

    @Test
    void pastAndTodayCannotBeChanged() {
        assertThatThrownBy(() -> calendar.setUnavailable(SITTER, LocalDate.of(2026, 11, 1), true, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Past days");
        assertThatThrownBy(() -> calendar.setUnavailable(SITTER, LocalDate.of(2026, 10, 20), false, T0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aSitterCanBlockAndUnblockAFreeDay() {
        assertThat(calendar.setUnavailable(SITTER, START, true, T0)).containsExactly(START);
        assertThat(calendar.unavailableDates(SITTER)).containsExactly(START);
        assertThat(calendar.setUnavailable(SITTER, START, false, T0)).isEmpty();
    }

    @Test
    void aBookedDayCannotBeBlocked() {
        repository.save(BookingFixtures.confirmed());

        assertThatThrownBy(() -> calendar.setUnavailable(SITTER, START.plusDays(1), true, T0))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("booked");
        // The day the stay ends is free (the sitter is not looking after anyone that night).
        assertThat(calendar.setUnavailable(SITTER, END, true, T0)).containsExactly(END);
    }

    @Test
    void availabilityIgnoresClosedBookingsAndClipsStaysToTheRequestedRange() {
        Booking declined = BookingFixtures.declined();
        repository.save(declined);
        calendar.requireAvailable("wing", START, END); // a declined request holds no dates

        repository.save(Booking.request("bk-held", "kit", "wing", "Luna", START.plusDays(1), END,
                RATE, PRICING, T0));
        Booking held = repository.findById("bk-held").orElseThrow();
        held.accept(SITTER, at(Duration.ofHours(1)), List.of());
        repository.save(held);

        // Range wider than the stay on both sides, then range starting inside, then range ending inside.
        assertThatThrownBy(() -> calendar.requireAvailable("wing", START.minusDays(3), END.plusDays(3)))
                .isInstanceOf(SitterUnavailableException.class);
        assertThatThrownBy(() -> calendar.requireAvailable("wing", START.plusDays(2), END.plusDays(3)))
                .isInstanceOf(SitterUnavailableException.class);
        assertThatThrownBy(() -> calendar.requireAvailable("wing", START.minusDays(3), START.plusDays(2)))
                .isInstanceOf(SitterUnavailableException.class);
        calendar.requireAvailable("wing", END, END.plusDays(2)); // after the stay: fine
    }

    @Test
    void blockedDaysAreReportedAsUnavailable() {
        unavailable.add("wing", START);

        assertThatThrownBy(() -> calendar.requireAvailable("wing", START, END))
                .isInstanceOf(SitterUnavailableException.class);
    }

    // --- Booking: refund summary and the charge filter ---------------------------------------------------

    private static Transaction refundOf(Booking booking) {
        return booking.transactions().stream()
                .filter(t -> t.kind() == TransactionKind.REFUND).findFirst().orElseThrow();
    }

    @Test
    void aCancelledPaidBookingShowsEachStageOfItsRefund() {
        Booking pending = BookingFixtures.paid();
        pending.cancel(OWNER, at(Duration.ofHours(3)));
        Transaction refund = refundOf(pending);
        assertThat(pending.paymentSummary()).isEqualTo(PaymentSummary.REFUND_PROCESSING);

        refund.startProcessing(at(Duration.ofHours(3)));
        assertThat(pending.paymentSummary()).isEqualTo(PaymentSummary.REFUND_PROCESSING);

        refund.succeed(at(Duration.ofHours(3)));
        assertThat(pending.paymentSummary()).isEqualTo(PaymentSummary.REFUNDED);

        Booking failed = BookingFixtures.paid();
        failed.cancel(OWNER, at(Duration.ofHours(3)));
        Transaction failedRefund = refundOf(failed);
        failedRefund.startProcessing(at(Duration.ofHours(3)));
        failedRefund.fail(FailureReason.INSUFFICIENT_FUNDS, at(Duration.ofHours(3)));
        assertThat(failed.paymentSummary()).isEqualTo(PaymentSummary.REFUND_FAILED);
    }

    @Test
    void paymentSummaryCoversUnpaidProcessingFailedAndNotDue() {
        assertThat(BookingFixtures.pending().paymentSummary()).isEqualTo(PaymentSummary.NOT_DUE);
        assertThat(BookingFixtures.confirmed().paymentSummary()).isEqualTo(PaymentSummary.UNPAID);
        assertThat(BookingFixtures.chargeInFlight().paymentSummary()).isEqualTo(PaymentSummary.PROCESSING);
        assertThat(BookingFixtures.chargeFailed().paymentSummary()).isEqualTo(PaymentSummary.PAYMENT_FAILED);
        assertThat(BookingFixtures.paid().paymentSummary()).isEqualTo(PaymentSummary.PAID);
    }

    // --- Small value types -------------------------------------------------------------------------------

    @Test
    void endedStatesAcceptOnlyDeclinedAndExpired() {
        assertThat(new EndedState(BookingStatus.DECLINED).rules()).isEmpty();
        assertThat(new EndedState(BookingStatus.EXPIRED).rules()).isEmpty();
        assertThatThrownBy(() -> new EndedState(BookingStatus.PENDING))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("not an ended state");
    }

    @Test
    void onlyThePartiesToABookingCountAsParties() {
        Booking booking = BookingFixtures.pending();

        assertThat(new BookingSituation(booking, OWNER, T0, List.of()).actorIsParty()).isTrue();
        assertThat(new BookingSituation(booking, SITTER, T0, List.of()).actorIsParty()).isTrue();
        assertThat(new BookingSituation(booking, OTHER_OWNER, T0, List.of()).actorIsParty()).isFalse();
        assertThat(new BookingSituation(booking, OTHER_SITTER, T0, List.of()).actorIsParty()).isFalse();
        assertThat(new BookingSituation(booking, ADMIN, T0, List.of()).actorIsParty()).isFalse();
    }

    @Test
    void unavailableDateKeysCompareBySitterAndDate() {
        var key = new UnavailableDateEntity.Key("wing", START);

        assertThat(key).isEqualTo(key)
                .isEqualTo(new UnavailableDateEntity.Key("wing", START))
                .hasSameHashCodeAs(new UnavailableDateEntity.Key("wing", START))
                .isNotEqualTo(new UnavailableDateEntity.Key("daniel", START))
                .isNotEqualTo(new UnavailableDateEntity.Key("wing", END))
                .isNotEqualTo("wing")
                .isNotEqualTo(null);
    }
}
