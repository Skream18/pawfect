package hk.pawfect.booking.persistence;

import hk.pawfect.payment.FailureReason;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.TransactionKind;
import hk.pawfect.payment.TransactionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;

/** A transaction as stored inside a booking row. Mirrors {@link hk.pawfect.payment.Transaction} exactly. */
@Embeddable
public class TransactionEmbeddable {

    @Column(nullable = false)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionKind kind;

    @Enumerated(EnumType.STRING)
    private PaymentMethod method;

    @Column(nullable = false)
    private long amountMinor;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;

    @Enumerated(EnumType.STRING)
    private FailureReason failureReason;

    protected TransactionEmbeddable() {
    }

    public TransactionEmbeddable(String id, TransactionKind kind, PaymentMethod method, long amountMinor,
                                 Instant createdAt, Instant updatedAt, TransactionStatus status,
                                 FailureReason failureReason) {
        this.id = id;
        this.kind = kind;
        this.method = method;
        this.amountMinor = amountMinor;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.status = status;
        this.failureReason = failureReason;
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

    public long amountMinor() {
        return amountMinor;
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
