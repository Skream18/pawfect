package hk.pawfect.booking;

import hk.pawfect.booking.persistence.BookingMapper;
import hk.pawfect.booking.persistence.JpaBookingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.List;

import static hk.pawfect.booking.BookingFixtures.OWNER;
import static hk.pawfect.booking.BookingFixtures.SITTER;
import static hk.pawfect.booking.BookingFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;

/** Round-trips every interesting booking state through the real Hibernate/H2 mapping, not just in memory. */
@DataJpaTest
@ActiveProfiles("test")
@Import({BookingMapper.class, JpaBookingRepository.class})
class BookingRepositoryTest {

    @Autowired
    private BookingRepository repository;

    @Test
    void roundTripsEveryInterestingStateExactly() {
        List<Booking> fixtures = List.of(
                BookingFixtures.pending(), BookingFixtures.confirmed(), BookingFixtures.chargeInFlight(),
                BookingFixtures.chargeFailed(), BookingFixtures.paid(), BookingFixtures.inProgress(),
                BookingFixtures.completed(), BookingFixtures.reviewed(), BookingFixtures.declined(),
                BookingFixtures.expired(), BookingFixtures.cancelled());

        for (Booking original : fixtures) {
            repository.save(original);
            Booking reloaded = repository.findById(original.id())
                    .orElseThrow(() -> new AssertionError("Not found after save: " + original.id()));

            assertRoundTripsExactly(original, reloaded);
        }
    }

    private void assertRoundTripsExactly(Booking original, Booking reloaded) {
        assertThat(reloaded.id()).as("id").isEqualTo(original.id());
        assertThat(reloaded.status()).as("status").isEqualTo(original.status());
        assertThat(reloaded.ownerId()).as("ownerId").isEqualTo(original.ownerId());
        assertThat(reloaded.sitterId()).as("sitterId").isEqualTo(original.sitterId());
        assertThat(reloaded.pets()).as("pets").isEqualTo(original.pets());
        assertThat(reloaded.startDate()).as("startDate").isEqualTo(original.startDate());
        assertThat(reloaded.endDate()).as("endDate").isEqualTo(original.endDate());
        assertThat(reloaded.nightlyRate()).as("nightlyRate").isEqualTo(original.nightlyRate());
        assertThat(reloaded.subtotal()).as("subtotal").isEqualTo(original.subtotal());
        assertThat(reloaded.serviceFee()).as("serviceFee").isEqualTo(original.serviceFee());
        assertThat(reloaded.sentAt()).as("sentAt").isEqualTo(original.sentAt());
        assertThat(reloaded.replyDeadline()).as("replyDeadline").isEqualTo(original.replyDeadline());
        assertThat(reloaded.confirmedAt()).as("confirmedAt").isEqualTo(original.confirmedAt());
        assertThat(reloaded.paymentDeadline()).as("paymentDeadline").isEqualTo(original.paymentDeadline());
        assertThat(reloaded.declineReason()).as("declineReason").isEqualTo(original.declineReason());
        assertThat(reloaded.cancellationReason()).as("cancellationReason").isEqualTo(original.cancellationReason());
        assertThat(reloaded.checkedInAt()).as("checkedInAt").isEqualTo(original.checkedInAt());
        assertThat(reloaded.completedAt()).as("completedAt").isEqualTo(original.completedAt());
        assertThat(reloaded.completedAutomatically()).as("completedAutomatically")
                .isEqualTo(original.completedAutomatically());
        assertThat(reloaded.reviewLeft()).as("reviewLeft").isEqualTo(original.reviewLeft());
        assertThat(reloaded.paymentSummary()).as("paymentSummary").isEqualTo(original.paymentSummary());

        assertThat(reloaded.transactions()).as("transactions").hasSameSizeAs(original.transactions());
        for (int i = 0; i < original.transactions().size(); i++) {
            var o = original.transactions().get(i);
            var r = reloaded.transactions().get(i);
            assertThat(r.id()).as("transaction id").isEqualTo(o.id());
            assertThat(r.kind()).as("transaction kind").isEqualTo(o.kind());
            assertThat(r.method()).as("transaction method").isEqualTo(o.method());
            assertThat(r.amount()).as("transaction amount").isEqualTo(o.amount());
            assertThat(r.status()).as("transaction status").isEqualTo(o.status());
            assertThat(r.failureReason()).as("transaction failureReason").isEqualTo(o.failureReason());
        }

        var now = at(Duration.ofHours(3));
        assertThat(reloaded.allowedActions(OWNER, now, List.of())).as("owner allowedActions")
                .isEqualTo(original.allowedActions(OWNER, now, List.of()));
        assertThat(reloaded.allowedActions(SITTER, now, List.of())).as("sitter allowedActions")
                .isEqualTo(original.allowedActions(SITTER, now, List.of()));
    }
}
