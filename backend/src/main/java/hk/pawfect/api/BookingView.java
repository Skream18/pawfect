package hk.pawfect.api;

import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingStatus;
import hk.pawfect.booking.CancellationReason;
import hk.pawfect.booking.DeclineReason;
import hk.pawfect.booking.PaymentSummary;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Money;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record BookingView(
        @Schema(requiredMode = REQUIRED) String id,
        @Schema(requiredMode = REQUIRED) String ownerId,
        @Schema(requiredMode = REQUIRED) String sitterId,
        @Schema(requiredMode = REQUIRED) String pets,
        @Schema(requiredMode = REQUIRED) LocalDate startDate,
        @Schema(requiredMode = REQUIRED) LocalDate endDate,
        @Schema(requiredMode = REQUIRED) long nights,
        @Schema(requiredMode = REQUIRED) BookingStatus status,
        DeclineReason declineReason,
        CancellationReason cancellationReason,
        @Schema(requiredMode = REQUIRED) Instant sentAt,
        @Schema(requiredMode = REQUIRED) Instant replyDeadline,
        Instant paymentDeadline,
        @Schema(requiredMode = REQUIRED) Money nightlyRate,
        @Schema(requiredMode = REQUIRED) Money subtotal,
        @Schema(requiredMode = REQUIRED) Money serviceFee,
        @Schema(requiredMode = REQUIRED) Money total,
        @Schema(requiredMode = REQUIRED) PaymentSummary paymentSummary,
        @Schema(requiredMode = REQUIRED, description = "What the requesting user may do now, decided by the server")
        List<BookingAction> allowedActions,
        @Schema(requiredMode = REQUIRED) List<TransactionView> transactions) {

    static BookingView of(Booking b, Actor actor, Instant now, List<Booking> sitterCalendar) {
        return new BookingView(b.id(), b.ownerId(), b.sitterId(), b.pets(), b.startDate(), b.endDate(), b.nights(),
                b.status(), b.declineReason(), b.cancellationReason(), b.sentAt(), b.replyDeadline(),
                b.paymentDeadline(), b.nightlyRate(), b.subtotal(), b.serviceFee(), b.total(), b.paymentSummary(),
                b.allowedActions(actor, now, sitterCalendar),
                b.transactions().stream().map(t -> TransactionView.of(b.id(), t)).toList());
    }
}
