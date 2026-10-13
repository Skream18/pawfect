package hk.pawfect.api;

import hk.pawfect.shared.Money;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record BookingCreateRequest(
        @Schema(requiredMode = REQUIRED) String sitterId,
        @Schema(requiredMode = REQUIRED) String pets,
        @Schema(requiredMode = REQUIRED) LocalDate startDate,
        @Schema(requiredMode = REQUIRED) LocalDate endDate,
        @Schema(requiredMode = REQUIRED, description = "The sitter's rate from their profile. Temporary: moves server-side with sitter profiles.")
        Money nightlyRate) {
}
