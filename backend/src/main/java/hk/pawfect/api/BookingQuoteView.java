package hk.pawfect.api;

import hk.pawfect.shared.Money;
import io.swagger.v3.oas.annotations.media.Schema;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record BookingQuoteView(
        @Schema(requiredMode = REQUIRED) long nights,
        @Schema(requiredMode = REQUIRED) Money subtotal,
        @Schema(requiredMode = REQUIRED) Money serviceFee,
        @Schema(requiredMode = REQUIRED) Money total) {
}
