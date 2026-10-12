package hk.pawfect.payment;

import hk.pawfect.shared.IllegalTransitionException;
import hk.pawfect.shared.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionTest {

    private static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");

    @Test
    void movesFromPendingThroughProcessingToSucceeded() {
        Transaction t = Transaction.charge(PaymentMethod.CARD, Money.hkd(1_000), NOW);

        t.startProcessing(NOW);
        t.succeed(NOW);

        assertThat(t.status()).isEqualTo(TransactionStatus.SUCCEEDED);
    }

    @Test
    void canFailBeforeOrDuringProcessingAndKeepsTheReason() {
        Transaction unreachable = Transaction.charge(PaymentMethod.WECHAT_PAY, Money.hkd(1_000), NOW);
        unreachable.fail(FailureReason.PROVIDER_UNAVAILABLE, NOW);

        Transaction declined = Transaction.charge(PaymentMethod.CARD, Money.hkd(1_000), NOW);
        declined.startProcessing(NOW);
        declined.fail(FailureReason.INSUFFICIENT_FUNDS, NOW);

        assertThat(unreachable.failureReason()).isEqualTo(FailureReason.PROVIDER_UNAVAILABLE);
        assertThat(declined.failureReason()).isEqualTo(FailureReason.INSUFFICIENT_FUNDS);
    }

    @Test
    void finishedTransactionsNeverChangeAgain() {
        Transaction t = Transaction.charge(PaymentMethod.CARD, Money.hkd(1_000), NOW);
        t.startProcessing(NOW);
        t.succeed(NOW);

        assertThatThrownBy(() -> t.fail(FailureReason.CARD_DECLINED, NOW)).isInstanceOf(IllegalTransitionException.class);
        assertThatThrownBy(() -> t.startProcessing(NOW)).isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void cannotSucceedWithoutProcessingFirst() {
        Transaction t = Transaction.charge(PaymentMethod.CARD, Money.hkd(1_000), NOW);

        assertThatThrownBy(() -> t.succeed(NOW)).isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void onlyASucceededChargeCanBeRefunded() {
        Transaction pending = Transaction.charge(PaymentMethod.CARD, Money.hkd(1_000), NOW);

        assertThatThrownBy(() -> Transaction.refundOf(pending, NOW)).isInstanceOf(IllegalArgumentException.class);
    }
}
