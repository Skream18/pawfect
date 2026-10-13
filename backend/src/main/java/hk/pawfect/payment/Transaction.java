package hk.pawfect.payment;

import hk.pawfect.shared.IllegalTransitionException;
import hk.pawfect.shared.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A single movement of money for a booking. Retrying a failed one creates a new transaction. */
public final class Transaction {

    private final String id;
    private final TransactionKind kind;
    private final PaymentMethod method;
    private final Money amount;
    private final Instant createdAt;
    private TransactionStatus status = TransactionStatus.PENDING;
    private FailureReason failureReason;
    private Instant updatedAt;

    private Transaction(TransactionKind kind, PaymentMethod method, Money amount, Instant now) {
        this.id = UUID.randomUUID().toString();
        this.kind = Objects.requireNonNull(kind);
        this.method = method;
        this.amount = Objects.requireNonNull(amount);
        this.createdAt = now;
        this.updatedAt = now;
    }

    private Transaction(String id, TransactionKind kind, PaymentMethod method, Money amount, Instant createdAt,
                        Instant updatedAt, TransactionStatus status, FailureReason failureReason) {
        this.id = Objects.requireNonNull(id);
        this.kind = Objects.requireNonNull(kind);
        this.method = method;
        this.amount = Objects.requireNonNull(amount);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.updatedAt = Objects.requireNonNull(updatedAt);
        this.status = Objects.requireNonNull(status);
        this.failureReason = failureReason;
    }

    /** Rebuilds a transaction from storage, bypassing the guarded status transitions. For persistence mappers only. */
    public static Transaction reconstitute(String id, TransactionKind kind, PaymentMethod method, Money amount,
            Instant createdAt, Instant updatedAt, TransactionStatus status, FailureReason failureReason) {
        return new Transaction(id, kind, method, amount, createdAt, updatedAt, status, failureReason);
    }

    public static Transaction charge(PaymentMethod method, Money amount, Instant now) {
        return new Transaction(TransactionKind.BOOKING_CHARGE, Objects.requireNonNull(method), amount, now);
    }

    /** Refunds always go back to the method the charge was paid with. */
    public static Transaction refundOf(Transaction charge, Instant now) {
        if (charge.kind != TransactionKind.BOOKING_CHARGE || charge.status != TransactionStatus.SUCCEEDED) {
            throw new IllegalArgumentException("Only a succeeded booking charge can be refunded");
        }
        return new Transaction(TransactionKind.REFUND, charge.method, charge.amount, now);
    }

    public static Transaction payout(Money amount, Instant now) {
        return new Transaction(TransactionKind.SITTER_PAYOUT, null, amount, now);
    }

    public void startProcessing(Instant now) {
        moveTo(TransactionStatus.PROCESSING, now);
    }

    public void succeed(Instant now) {
        moveTo(TransactionStatus.SUCCEEDED, now);
    }

    public void fail(FailureReason reason, Instant now) {
        moveTo(TransactionStatus.FAILED, now);
        this.failureReason = Objects.requireNonNull(reason);
    }

    private void moveTo(TransactionStatus next, Instant now) {
        if (!status.canMoveTo(next)) throw new IllegalTransitionException(next, status);
        this.status = next;
        this.updatedAt = now;
    }

    public String id() {
        return id;
    }

    public TransactionKind kind() {
        return kind;
    }

    public PaymentMethod method() {
        return method;
    }

    public Money amount() {
        return amount;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public TransactionStatus status() {
        return status;
    }

    public FailureReason failureReason() {
        return failureReason;
    }
}
