package hk.pawfect.verification.persistence;

import hk.pawfect.verification.BackgroundCheck;
import hk.pawfect.verification.VerificationApplication;
import hk.pawfect.verification.VerificationDocument;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

@Component
public class VerificationApplicationMapper {

    public VerificationApplicationEntity toEntity(VerificationApplication application) {
        VerificationApplicationEntity entity = new VerificationApplicationEntity();
        entity.setId(application.id());
        entity.setSitterId(application.sitterId());
        entity.setStatus(application.status());
        entity.setSubmittedAt(application.submittedAt());
        entity.setClaimedBy(application.claimedBy());
        entity.setRevisionNote(application.revisionNote());
        entity.setRevisionDeadline(application.revisionDeadline());
        entity.setRejectionReason(application.rejectionReason());
        entity.setReapplyAfter(application.reapplyAfter());
        entity.setDecidedAt(application.decidedAt());
        entity.setDocuments(new ArrayList<>(application.documents().stream()
                .map(document -> new VerificationDocumentEmbeddable(document.kind(), document.fileName(),
                        document.mediaType(), document.content()))
                .toList()));
        entity.setBackgroundChecks(new ArrayList<>(application.backgroundChecks().stream()
                .map(check -> new BackgroundCheckEmbeddable(check.id(), check.method(), check.status(),
                        check.startedAt(), check.completedAt()))
                .toList()));
        return entity;
    }

    public VerificationApplication toDomain(VerificationApplicationEntity entity) {
        return VerificationApplication.reconstitute(entity.getId(), entity.getSitterId(), entity.getStatus(),
                entity.getDocuments().stream()
                        .map(document -> VerificationDocument.reconstitute(document.kind(), document.fileName(),
                                document.mediaType(), document.content()))
                        .toList(),
                entity.getBackgroundChecks().stream()
                        .map(check -> BackgroundCheck.reconstitute(check.id(), check.method(), check.status(),
                                check.startedAt(), check.completedAt()))
                        .toList(),
                entity.getSubmittedAt(), entity.getClaimedBy(), entity.getRevisionNote(), entity.getRevisionDeadline(),
                entity.getRejectionReason(), entity.getReapplyAfter(), entity.getDecidedAt());
    }
}
