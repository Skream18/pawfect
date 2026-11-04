package hk.pawfect.booking;

import hk.pawfect.booking.state.BookingStates;
import hk.pawfect.booking.state.CancelledState;
import hk.pawfect.payment.TransactionKind;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static hk.pawfect.booking.BookingFixtures.OWNER;
import static hk.pawfect.booking.BookingFixtures.SITTER;
import static hk.pawfect.booking.BookingFixtures.STAY_END;
import static hk.pawfect.booking.BookingFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;

/** Each state owns the behaviour that differs between statuses (report §4.3.5 A, Figure 20). */
class BookingStateBehaviourTest {

    @Test
    void everyStatusMapsToItsOwnStateClass() {
        for (BookingStatus status : BookingStatus.values()) {
            BookingState state = BookingStates.of(status);
            assertThat(state.status()).isEqualTo(status);
            assertThat(state.statusName()).isEqualTo(status.name());
            assertThat(state.isTerminal()).isEqualTo(status.isTerminal());
            assertThat(state.holdsDates()).isEqualTo(status.holdsDates());
        }
        assertThat(BookingStates.of(BookingStatus.CANCELLED)).isInstanceOf(CancelledState.class);
    }

    @Test
    void pendingExpiresAtItsReplyDeadlineOnly() {
        Booking b = BookingFixtures.pending();
        assertThat(BookingStates.of(BookingStatus.PENDING).isTerminal()).isFalse();
        assertThat(b.applyTimeouts(b.replyDeadline().minusSeconds(1))).isFalse();
        assertThat(b.applyTimeouts(b.replyDeadline())).isTrue();
        assertThat(b.status()).isEqualTo(BookingStatus.EXPIRED);
    }

    @Test
    void pendingGivesWayToAnotherBookingButNoOtherStateDoes() {
        Booking pending = BookingFixtures.pending();
        assertThat(pending.declineBecauseDatesTaken()).isTrue();
        assertThat(pending.status()).isEqualTo(BookingStatus.DECLINED);
        assertThat(pending.declineReason()).isEqualTo(DeclineReason.DATES_UNAVAILABLE);
        assertThat(BookingFixtures.confirmed().declineBecauseDatesTaken()).isFalse();
        assertThat(BookingFixtures.completed().declineBecauseDatesTaken()).isFalse();
    }

    @Test
    void acceptingOpensThePaymentWindowOnEnteringConfirmed() {
        Booking b = BookingFixtures.confirmed();
        assertThat(b.confirmedAt()).isEqualTo(at(Duration.ofHours(1)));
        assertThat(b.paymentDeadline()).isEqualTo(at(Duration.ofHours(25)));
    }

    @Test
    void unpaidConfirmedIsCancelledAtThePaymentDeadline() {
        Booking b = BookingFixtures.confirmed();
        assertThat(b.applyTimeouts(b.paymentDeadline())).isTrue();
        assertThat(b.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(b.cancellationReason()).isEqualTo(CancellationReason.PAYMENT_NOT_COMPLETED);
    }

    @Test
    void cancellationReasonDependsOnTheStateItLeaves() {
        assertThat(BookingFixtures.cancelled().cancellationReason()).isEqualTo(CancellationReason.OWNER_WITHDREW);

        Booking byOwner = BookingFixtures.confirmed();
        byOwner.cancel(OWNER, at(Duration.ofHours(3)));
        assertThat(byOwner.cancellationReason()).isEqualTo(CancellationReason.OWNER_CANCELLED);

        Booking bySitter = BookingFixtures.confirmed();
        bySitter.cancel(SITTER, at(Duration.ofHours(3)));
        assertThat(bySitter.cancellationReason()).isEqualTo(CancellationReason.SITTER_CANCELLED);
    }

    @Test
    void enteringCancelledRefundsAPaidBookingAndNothingElse() {
        Booking paid = BookingFixtures.paid();
        paid.cancel(OWNER, at(Duration.ofHours(3)));
        assertThat(paid.transactions()).extracting(t -> t.kind()).contains(TransactionKind.REFUND);

        Booking unpaid = BookingFixtures.confirmed();
        unpaid.cancel(OWNER, at(Duration.ofHours(3)));
        assertThat(unpaid.transactions()).isEmpty();
    }

    @Test
    void checkingInRecordsTheTimeOnEnteringInProgress() {
        Booking b = BookingFixtures.inProgress();
        assertThat(b.checkedInAt()).isNotNull();
        assertThat(b.status()).isEqualTo(BookingStatus.IN_PROGRESS);
    }

    @Test
    void inProgressIsCheckedOutAutomaticallyADayAfterTheStay() {
        Booking b = BookingFixtures.inProgress();
        assertThat(b.applyTimeouts(STAY_END.plus(Duration.ofHours(24)).minusSeconds(1))).isFalse();
        assertThat(b.applyTimeouts(STAY_END.plus(Duration.ofHours(24)))).isTrue();
        assertThat(b.status()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(b.completedAutomatically()).isTrue();
    }

    @Test
    void enteringCompletedPaysTheSitterOnceWhoeverCompletesIt() {
        Booking manual = BookingFixtures.completed();
        assertThat(manual.completedAutomatically()).isFalse();
        assertThat(manual.transactions().stream().filter(t -> t.kind() == TransactionKind.SITTER_PAYOUT)).hasSize(1);
        assertThat(manual.allowedActions(OWNER, STAY_END, java.util.List.of())).contains(BookingAction.LEAVE_REVIEW);
    }

    @Test
    void endedStatesHaveNoTimeoutsAndNoMoves() {
        for (Booking b : new Booking[] {BookingFixtures.declined(), BookingFixtures.expired(), BookingFixtures.cancelled(),
                BookingFixtures.reviewed()}) {
            assertThat(b.applyTimeouts(STAY_END.plus(Duration.ofDays(30)))).isFalse();
            assertThat(BookingStates.of(b.status()).isTerminal()).isTrue();
        }
    }
}
