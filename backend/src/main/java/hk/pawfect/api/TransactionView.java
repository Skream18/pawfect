package hk.pawfect.api;

import hk.pawfect.payment.FailureReason;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.Transaction;
import hk.pawfect.payment.TransactionKind;
import hk.pawfect.payment.TransactionStatus;
import hk.pawfect.shared.Money;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

public record TransactionView(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bookingId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TransactionKind kind,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TransactionStatus status,
        @Schema(description = "Absent for sitter payouts") PaymentMethod method,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Money amount,
        FailureReason failureReason,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant updatedAt) {

    static TransactionView of(String bookingId, Transaction t) {
        return new TransactionView(t.id(), bookingId, t.kind(), t.status(), t.method(), t.amount(),
                t.failureReason(), t.createdAt(), t.updatedAt());
    }
}
