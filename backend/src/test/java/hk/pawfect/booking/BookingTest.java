package hk.pawfect.booking;

import hk.pawfect.payment.FailureReason;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.Transaction;
import hk.pawfect.payment.TransactionKind;
import hk.pawfect.payment.TransactionStatus;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.IllegalTransitionException;
import hk.pawfect.shared.Money;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static hk.pawfect.booking.BookingFixtures.END;
import static hk.pawfect.booking.BookingFixtures.OTHER_OWNER;
import static hk.pawfect.booking.BookingFixtures.OWNER;
import static hk.pawfect.booking.BookingFixtures.PRICING;
import static hk.pawfect.booking.BookingFixtures.RATE;
import static hk.pawfect.booking.BookingFixtures.SITTER;
import static hk.pawfect.booking.BookingFixtures.START;
import static hk.pawfect.booking.BookingFixtures.STAY_END;
import static hk.pawfect.booking.BookingFixtures.STAY_START;
import static hk.pawfect.booking.BookingFixtures.T0;
import static hk.pawfect.booking.BookingFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest {

    @Nested
    class Requesting {

        @Test
        void startsPendingWithTheSubtotalPlusServiceFee() {
            Booking b = BookingFixtures.pending();

            assertThat(b.status()).isEqualTo(BookingStatus.PENDING);
            assertThat(b.nights()).isEqualTo(3);
            assertThat(b.subtotal()).isEqualTo(Money.hkd(66_000));
            assertThat(b.serviceFee()).isEqualTo(Money.hkd(7_920));
            assertThat(b.total()).isEqualTo(Money.hkd(73_920));
            assertThat(b.paymentSummary()).isEqualTo(PaymentSummary.NOT_DUE);
        }

        @Test
        void replyDeadlineIs24HoursAfterSending() {
            assertThat(BookingFixtures.pending().replyDeadline()).isEqualTo(T0.plus(Duration.ofHours(24)));
        }

        @Test
        void replyDeadlineIsTheStayStartWhenThatComesFirst() {
            Instant sixHoursBefore = HongKong.startOf(START).minus(Duration.ofHours(6));
            Booking b = Booking.request("bk-2", "mei", "wing", "Bao", START, END, RATE, PRICING, sixHoursBefore);

            assertThat(b.replyDeadline()).isEqualTo(HongKong.startOf(START));
        }

        @Test
        void cannotRequestAStayThatHasAlreadyStarted() {
            assertThatThrownBy(() -> Booking.request("bk-2", "mei", "wing", "Bao", START, END, RATE, PRICING,
                    STAY_START.plus(Duration.ofMinutes(1))))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class RespondingToARequest {

        @Test
        void acceptingConfirmsAndSetsThePaymentDeadline() {
            Booking b = BookingFixtures.pending();
            Instant now = at(Duration.ofHours(1));

            b.accept(SITTER, now, List.of());

            assertThat(b.status()).isEqualTo(BookingStatus.CONFIRMED);
            assertThat(b.paymentDeadline()).isEqualTo(now.plus(Duration.ofHours(24)));
            assertThat(b.paymentSummary()).isEqualTo(PaymentSummary.UNPAID);
        }

        @Test
        void paymentDeadlineIsTheStayStartWhenThatComesFirst() {
            Instant sentAt = STAY_START.minus(Duration.ofHours(10));
            Booking b = Booking.request("bk-2", "mei", "wing", "Bao", START, END, RATE, PRICING, sentAt);

            b.accept(SITTER, sentAt.plus(Duration.ofHours(1)), List.of());

            assertThat(b.paymentDeadline()).isEqualTo(STAY_START);
        }

        @Test
        void cannotAcceptAfterTheReplyDeadline() {
            Booking b = BookingFixtures.pending();

            assertThatThrownBy(() -> b.accept(SITTER, at(Duration.ofHours(24)), List.of()))
                    .isInstanceOf(IllegalTransitionException.class);
        }

        @Test
        void cannotAcceptWhenTheSitterIsAlreadyBookedForOverlappingDates() {
            Booking clash = Booking.request("bk-other", "kit", "wing", "Luna", START.plusDays(2), END.plusDays(2),
                    RATE, PRICING, T0);
            clash.accept(SITTER, T0, List.of());
            Booking b = BookingFixtures.pending();

            assertThat(b.allowedActions(SITTER, at(Duration.ofHours(1)), List.of(clash)))
                    .doesNotContain(BookingAction.ACCEPT);
            assertThatThrownBy(() -> b.accept(SITTER, at(Duration.ofHours(1)), List.of(clash)))
                    .isInstanceOf(IllegalTransitionException.class);
        }

        @Test
        void aStayThatStartsTheDayAnotherEndsDoesNotClash() {
            Booking before = Booking.request("bk-other", "kit", "wing", "Luna", START.minusDays(3), START,
                    RATE, PRICING, T0);
            before.accept(SITTER, T0, List.of());
            Booking b = BookingFixtures.pending();

            b.accept(SITTER, at(Duration.ofHours(1)), List.of(before));

            assertThat(b.status()).isEqualTo(BookingStatus.CONFIRMED);
        }

        @Test
        void decliningRecordsThatTheSitterSaidNo() {
            Booking b = BookingFixtures.declined();

            assertThat(b.status()).isEqualTo(BookingStatus.DECLINED);
            assertThat(b.declineReason()).isEqualTo(DeclineReason.SITTER_DECLINED);
        }

        @Test
        void expiresAtTheReplyDeadlineAndNotBefore() {
            Booking b = BookingFixtures.pending();

            assertThat(b.applyTimeouts(at(Duration.ofHours(24)).minusSeconds(1))).isFalse();
            assertThat(b.applyTimeouts(at(Duration.ofHours(24)))).isTrue();
            assertThat(b.status()).isEqualTo(BookingStatus.EXPIRED);
        }

        @Test
        void onlyAPendingRequestIsDeclinedForTakenDates() {
            Booking pending = BookingFixtures.pending();
            Booking confirmed = BookingFixtures.confirmed();

            assertThat(pending.declineBecauseDatesTaken()).isTrue();
            assertThat(pending.declineReason()).isEqualTo(DeclineReason.DATES_UNAVAILABLE);
            assertThat(confirmed.declineBecauseDatesTaken()).isFalse();
            assertThat(confirmed.status()).isEqualTo(BookingStatus.CONFIRMED);
        }
    }

    @Nested
    class PayingForABooking {

        @Test
        void createsAChargeForTheTotal() {
            Booking b = BookingFixtures.confirmed();

            Transaction charge = b.pay(OWNER, PaymentMethod.CARD, at(Duration.ofHours(2)));

            assertThat(charge.kind()).isEqualTo(TransactionKind.BOOKING_CHARGE);
            assertThat(charge.amount()).isEqualTo(b.total());
            assertThat(b.paymentSummary()).isEqualTo(PaymentSummary.PROCESSING);
        }

        @Test
        void cannotPayTwiceWhileAChargeIsInFlightOrAfterItSucceeded() {
            assertThatThrownBy(() -> BookingFixtures.chargeInFlight().pay(OWNER, PaymentMethod.CARD, at(Duration.ofHours(3))))
                    .isInstanceOf(IllegalTransitionException.class);
            assertThatThrownBy(() -> BookingFixtures.paid().pay(OWNER, PaymentMethod.CARD, at(Duration.ofHours(3))))
                    .isInstanceOf(IllegalTransitionException.class);
        }

        @Test
        void aFailedChargeCanBeRetriedAsANewTransaction() {
            Booking b = BookingFixtures.chargeFailed();
            assertThat(b.paymentSummary()).isEqualTo(PaymentSummary.PAYMENT_FAILED);
            assertThat(b.transactions().getFirst().failureReason()).isEqualTo(FailureReason.INSUFFICIENT_FUNDS);

            b.pay(OWNER, PaymentMethod.WECHAT_PAY, at(Duration.ofHours(4)));

            assertThat(b.transactions()).hasSize(2);
            assertThat(b.paymentSummary()).isEqualTo(PaymentSummary.PROCESSING);
        }

        @Test
        void anUnpaidBookingIsCancelledAtThePaymentDeadline() {
            Booking b = BookingFixtures.confirmed();

            assertThat(b.applyTimeouts(b.paymentDeadline().minusSeconds(1))).isFalse();
            assertThat(b.applyTimeouts(b.paymentDeadline())).isTrue();
            assertThat(b.status()).isEqualTo(BookingStatus.CANCELLED);
            assertThat(b.cancellationReason()).isEqualTo(CancellationReason.PAYMENT_NOT_COMPLETED);
        }

        @Test
        void theDeadlineDoesNotCancelAPaidBookingOrOneWithAChargeInFlight() {
            Booking paid = BookingFixtures.paid();
            Booking inFlight = BookingFixtures.chargeInFlight();

            assertThat(paid.applyTimeouts(at(Duration.ofDays(2)))).isFalse();
            assertThat(inFlight.applyTimeouts(at(Duration.ofDays(2)))).isFalse();
            assertThat(paid.status()).isEqualTo(BookingStatus.CONFIRMED);
            assertThat(inFlight.status()).isEqualTo(BookingStatus.CONFIRMED);
        }
    }

    @Nested
    class Cancelling {

        @Test
        void anOwnerWithdrawingAPendingRequestPaysNothing() {
            Booking b = BookingFixtures.cancelled();

            assertThat(b.cancellationReason()).isEqualTo(CancellationReason.OWNER_WITHDREW);
            assertThat(b.transactions()).isEmpty();
            assertThat(b.paymentSummary()).isEqualTo(PaymentSummary.NOT_DUE);
        }

        @Test
        void cancellingAPaidBookingRefundsEverythingToTheSameMethod() {
            Booking b = BookingFixtures.paid();
            Transaction charge = b.transactions().getFirst();

            b.cancel(SITTER, at(Duration.ofHours(5)));

            Transaction refund = b.transactions().getLast();
            assertThat(b.cancellationReason()).isEqualTo(CancellationReason.SITTER_CANCELLED);
            assertThat(refund.kind()).isEqualTo(TransactionKind.REFUND);
            assertThat(refund.amount()).isEqualTo(charge.amount());
            assertThat(refund.method()).isEqualTo(PaymentMethod.WECHAT_PAY);
            assertThat(b.paymentSummary()).isEqualTo(PaymentSummary.REFUND_PROCESSING);

            refund.startProcessing(at(Duration.ofHours(6)));
            refund.succeed(at(Duration.ofHours(6)));
            assertThat(b.paymentSummary()).isEqualTo(PaymentSummary.REFUNDED);
        }

        @Test
        void cannotCancelWhileAChargeIsInFlight() {
            assertThatThrownBy(() -> BookingFixtures.chargeInFlight().cancel(OWNER, at(Duration.ofHours(3))))
                    .isInstanceOf(IllegalTransitionException.class);
        }

        @Test
        void nobodyCanCancelOnceTheStayHasStarted() {
            Booking b = BookingFixtures.inProgress();
            Instant now = STAY_START.plus(Duration.ofDays(1));

            assertThatThrownBy(() -> b.cancel(OWNER, now)).isInstanceOf(IllegalTransitionException.class);
            assertThatThrownBy(() -> b.cancel(SITTER, now)).isInstanceOf(IllegalTransitionException.class);
        }

        @Test
        void someoneOutsideTheBookingCannotCancelIt() {
            assertThatThrownBy(() -> BookingFixtures.confirmed().cancel(OTHER_OWNER, at(Duration.ofHours(2))))
                    .isInstanceOf(IllegalTransitionException.class);
        }
    }

    @Nested
    class TheStay {

        @Test
        void cannotCheckInBeforeTheStartDateEvenWhenPaid() {
            assertThatThrownBy(() -> BookingFixtures.paid().checkIn(SITTER, STAY_START.minusSeconds(1)))
                    .isInstanceOf(IllegalTransitionException.class);
        }

        @Test
        void cannotCheckInToAnUnpaidBooking() {
            assertThatThrownBy(() -> BookingFixtures.confirmed().checkIn(SITTER, STAY_START.plus(Duration.ofHours(1))))
                    .isInstanceOf(IllegalTransitionException.class);
        }

        @Test
        void checkingInStartsTheStayAndUnlocksPhotoUpdates() {
            Booking b = BookingFixtures.inProgress();

            assertThat(b.status()).isEqualTo(BookingStatus.IN_PROGRESS);
            assertThat(b.allowedActions(SITTER, STAY_START.plus(Duration.ofDays(1)), List.of()))
                    .containsExactly(BookingAction.CHECK_OUT, BookingAction.SEND_MESSAGE, BookingAction.SEND_PHOTO_UPDATE);
            assertThat(b.allowedActions(OWNER, STAY_START.plus(Duration.ofDays(1)), List.of()))
                    .containsExactly(BookingAction.SEND_MESSAGE);
        }

        @Test
        void checkingOutCompletesAndPaysTheSitterTheSubtotal() {
            Booking b = BookingFixtures.completed();

            Transaction payout = b.transactions().getLast();
            assertThat(b.status()).isEqualTo(BookingStatus.COMPLETED);
            assertThat(b.completedAutomatically()).isFalse();
            assertThat(payout.kind()).isEqualTo(TransactionKind.SITTER_PAYOUT);
            assertThat(payout.amount()).isEqualTo(b.subtotal());
            assertThat(payout.status()).isEqualTo(TransactionStatus.PENDING);
            assertThat(b.paymentSummary()).isEqualTo(PaymentSummary.PAID);
        }

        @Test
        void completesItself24HoursAfterTheStayEndsIfNobodyChecksOut() {
            Booking b = BookingFixtures.inProgress();
            Instant cutoff = STAY_END.plus(Duration.ofHours(24));

            assertThat(b.applyTimeouts(cutoff.minusSeconds(1))).isFalse();
            assertThat(b.applyTimeouts(cutoff)).isTrue();
            assertThat(b.status()).isEqualTo(BookingStatus.COMPLETED);
            assertThat(b.completedAutomatically()).isTrue();
            assertThat(b.transactions().getLast().kind()).isEqualTo(TransactionKind.SITTER_PAYOUT);
        }

        @Test
        void theOwnerCanReviewOnceAfterCompletion() {
            Booking b = BookingFixtures.completed();
            Instant later = STAY_END.plus(Duration.ofDays(30));

            b.leaveReview(OWNER, later);

            assertThat(b.reviewLeft()).isTrue();
            assertThatThrownBy(() -> b.leaveReview(OWNER, later)).isInstanceOf(IllegalTransitionException.class);
        }

        @Test
        void chatIsReadOnlyAfterTheBookingEnds() {
            for (Booking ended : List.of(BookingFixtures.completed(), BookingFixtures.declined(),
                    BookingFixtures.expired(), BookingFixtures.cancelled())) {
                assertThat(ended.allowedActions(OWNER, STAY_END.plus(Duration.ofDays(3)), List.of()))
                        .doesNotContain(BookingAction.SEND_MESSAGE);
            }
        }
    }

    @Test
    void declinedExpiredAndCancelledBookingsAllowNothing() {
        LocalDate later = END.plusDays(1);
        assertThat(BookingFixtures.declined().allowedActions(SITTER, HongKong.startOf(later), List.of())).isEmpty();
        assertThat(BookingFixtures.expired().allowedActions(OWNER, HongKong.startOf(later), List.of())).isEmpty();
        assertThat(BookingFixtures.cancelled().allowedActions(OWNER, HongKong.startOf(later), List.of())).isEmpty();
    }
}
