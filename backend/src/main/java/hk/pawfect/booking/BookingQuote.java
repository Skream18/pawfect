package hk.pawfect.booking;

import hk.pawfect.shared.Money;

public record BookingQuote(long nights, Money subtotal, Money serviceFee, Money total) {
}
