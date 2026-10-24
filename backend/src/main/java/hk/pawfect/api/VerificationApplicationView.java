package hk.pawfect.api;

import hk.pawfect.shared.Actor;
import hk.pawfect.verification.BackgroundCheck;
import hk.pawfect.verification.BackgroundCheckMethod;
import hk.pawfect.verification.BackgroundCheckStatus;
import hk.pawfect.verification.DocumentKind;
import hk.pawfect.verification.VerificationAction;
import hk.pawfect.verification.VerificationApplication;
import hk.pawfect.verification.VerificationDocument;
import hk.pawfect.verification.VerificationStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record VerificationApplicationView(
        @Schema(requiredMode = REQUIRED) String id,
        @Schema(requiredMode = REQUIRED) String sitterId,
        @Schema(requiredMode = REQUIRED) VerificationStatus status,
        @Schema(requiredMode = REQUIRED, description = "Owners see approved sitters as Verified") boolean approved,
        @Schema(requiredMode = REQUIRED) List<DocumentView> documents,
        @Schema(requiredMode = REQUIRED) Instant submittedAt,
        String claimedBy,
        String revisionNote,
        LocalDate revisionDeadline,
        String rejectionReason,
        LocalDate reapplyAfter,
        Instant decidedAt,
        @Schema(requiredMode = REQUIRED) List<BackgroundCheckView> backgroundChecks,
        @Schema(requiredMode = REQUIRED, description = "What the requesting user may do now, decided by the server")
        List<VerificationAction> allowedActions) {

    public record DocumentView(
            @Schema(requiredMode = REQUIRED) DocumentKind kind,
            @Schema(requiredMode = REQUIRED) String fileName,
            @Schema(requiredMode = REQUIRED) String mediaType,
            @Schema(requiredMode = REQUIRED) int sizeBytes) {

        static DocumentView of(VerificationDocument document) {
            return new DocumentView(document.kind(), document.fileName(), document.mediaType(), document.sizeBytes());
        }
    }

    public record BackgroundCheckView(
            @Schema(requiredMode = REQUIRED) String id,
            @Schema(requiredMode = REQUIRED) BackgroundCheckMethod method,
            @Schema(requiredMode = REQUIRED) BackgroundCheckStatus status,
            @Schema(requiredMode = REQUIRED) Instant startedAt,
            Instant completedAt) {

        static BackgroundCheckView of(BackgroundCheck c) {
            return new BackgroundCheckView(c.id(), c.method(), c.status(), c.startedAt(), c.completedAt());
        }
    }

    static VerificationApplicationView of(VerificationApplication a, Actor actor, Instant now) {
        return new VerificationApplicationView(a.id(), a.sitterId(), a.status(), a.approved(),
                a.documents().stream().map(DocumentView::of).toList(),
                a.submittedAt(), a.claimedBy(), a.revisionNote(), a.revisionDeadline(), a.rejectionReason(),
                a.reapplyAfter(), a.decidedAt(),
                a.backgroundChecks().stream().map(BackgroundCheckView::of).toList(),
                a.allowedActions(actor, now));
    }
}
