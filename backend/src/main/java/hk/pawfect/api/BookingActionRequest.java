package hk.pawfect.api;

import hk.pawfect.payment.PaymentMethod;

/** Only {@code method} is used today, by Pay for booking; other actions ignore the body. */
public record BookingActionRequest(PaymentMethod method) {
}
