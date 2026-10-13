package hk.pawfect.api;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record BookingCreateRequest(
        @Schema(requiredMode = REQUIRED) String sitterId,
        @Schema(requiredMode = REQUIRED) String pets,
        @Schema(requiredMode = REQUIRED) LocalDate startDate,
        @Schema(requiredMode = REQUIRED) LocalDate endDate) {
}
