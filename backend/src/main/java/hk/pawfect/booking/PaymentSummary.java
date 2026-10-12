package hk.pawfect.booking;

/** The single payment state a booking shows, derived from its transactions. */
public enum PaymentSummary {
    NOT_DUE,
    UNPAID,
    PROCESSING,
    PAYMENT_FAILED,
    PAID,
    REFUND_PROCESSING,
    REFUND_FAILED,
    REFUNDED
}
