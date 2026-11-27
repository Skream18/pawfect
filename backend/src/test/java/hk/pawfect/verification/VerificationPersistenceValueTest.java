package hk.pawfect.verification;

import hk.pawfect.verification.persistence.BackgroundCheckEmbeddable;
import hk.pawfect.verification.persistence.VerificationApplicationEntity;
import hk.pawfect.verification.persistence.VerificationApplicationMapper;
import hk.pawfect.verification.persistence.VerificationDocumentEmbeddable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VerificationPersistenceValueTest {

    private static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");

    @Test
    void embeddablesExposeValuesAndImplementValueEquality() {
        BackgroundCheckEmbeddable check = new BackgroundCheckEmbeddable("c1", BackgroundCheckMethod.MANUAL,
                BackgroundCheckStatus.PASSED, NOW, NOW);
        BackgroundCheckEmbeddable sameCheck = new BackgroundCheckEmbeddable("c1", BackgroundCheckMethod.MANUAL,
                BackgroundCheckStatus.PASSED, NOW, NOW);
        VerificationDocumentEmbeddable document = new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID,
                "id.pdf", "application/pdf", new byte[] {1});
        VerificationDocumentEmbeddable sameDocument = new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID,
                "id.pdf", "application/pdf", new byte[] {1});

        assertThat(check.id()).isEqualTo("c1");
        assertThat(check.method()).isEqualTo(BackgroundCheckMethod.MANUAL);
        assertThat(check.status()).isEqualTo(BackgroundCheckStatus.PASSED);
        assertThat(check.startedAt()).isEqualTo(NOW);
        assertThat(check.completedAt()).isEqualTo(NOW);
        assertThat(check).isEqualTo(sameCheck).hasSameHashCodeAs(sameCheck);
        assertThat(check).isEqualTo(check);
        assertThat(check).isNotEqualTo(new Object());
        assertThat(check).isNotEqualTo(null);
        assertThat(check).isNotEqualTo(new BackgroundCheckEmbeddable("other", BackgroundCheckMethod.MANUAL,
                BackgroundCheckStatus.PASSED, NOW, NOW));
        assertThat(check).isNotEqualTo(new BackgroundCheckEmbeddable("c1", BackgroundCheckMethod.PROVIDER,
                BackgroundCheckStatus.PASSED, NOW, NOW));
        assertThat(check).isNotEqualTo(new BackgroundCheckEmbeddable("c1", BackgroundCheckMethod.MANUAL,
                BackgroundCheckStatus.FAILED, NOW, NOW));
        assertThat(check).isNotEqualTo(new BackgroundCheckEmbeddable("c1", BackgroundCheckMethod.MANUAL,
                BackgroundCheckStatus.PASSED, NOW.plusSeconds(1), NOW));
        assertThat(check).isNotEqualTo(new BackgroundCheckEmbeddable("c1", BackgroundCheckMethod.MANUAL,
                BackgroundCheckStatus.PASSED, NOW, null));
        assertThat(document.kind()).isEqualTo(DocumentKind.GOVERNMENT_ID);
        assertThat(document.fileName()).isEqualTo("id.pdf");
        assertThat(document.mediaType()).isEqualTo("application/pdf");
        assertThat(document.content()).containsExactly(1);
        assertThat(document).isEqualTo(sameDocument).hasSameHashCodeAs(sameDocument);
        assertThat(document).isEqualTo(document);
        assertThat(document).isNotEqualTo(new Object());
        assertThat(document).isNotEqualTo(null);
        assertThat(document).isNotEqualTo(new VerificationDocumentEmbeddable(DocumentKind.PROOF_OF_ADDRESS,
                "id.pdf", "application/pdf", new byte[] {1}));
        assertThat(document).isNotEqualTo(new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID,
                "other.pdf", "application/pdf", new byte[] {1}));
        assertThat(document).isNotEqualTo(new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID,
                "id.pdf", "image/png", new byte[] {1}));
        assertThat(document).isNotEqualTo(new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID,
                "id.pdf", "application/pdf", new byte[] {2}));
    }

    @Test
    void entityGettersAndSettersRoundTripAllFields() {
        VerificationApplication application = VerificationApplication.reconstitute("va-1", "ivy",
                VerificationStatus.SUBMITTED,
                List.of(VerificationDocument.reconstitute(DocumentKind.PROOF_OF_ADDRESS, "address.pdf",
                        "application/pdf", new byte[] {2})),
                List.of(BackgroundCheck.reconstitute("c2", BackgroundCheckMethod.PROVIDER,
                        BackgroundCheckStatus.PENDING, NOW, null)),
                NOW, "sam", "note", NOW.atZone(java.time.ZoneOffset.UTC).toLocalDate(), "reason",
                NOW.atZone(java.time.ZoneOffset.UTC).toLocalDate(), NOW);
        VerificationApplicationEntity entity = new VerificationApplicationMapper().toEntity(application);

        assertThat(entity.getId()).isEqualTo("va-1");
        assertThat(entity.getSitterId()).isEqualTo("ivy");
        assertThat(entity.getStatus()).isEqualTo(VerificationStatus.SUBMITTED);
        assertThat(entity.getSubmittedAt()).isEqualTo(NOW);
        assertThat(entity.getClaimedBy()).isEqualTo("sam");
        assertThat(entity.getRevisionNote()).isEqualTo("note");
        assertThat(entity.getRevisionDeadline()).isEqualTo(NOW.atZone(java.time.ZoneOffset.UTC).toLocalDate());
        assertThat(entity.getRejectionReason()).isEqualTo("reason");
        assertThat(entity.getReapplyAfter()).isEqualTo(NOW.atZone(java.time.ZoneOffset.UTC).toLocalDate());
        assertThat(entity.getDecidedAt()).isEqualTo(NOW);
        assertThat(entity.getDocuments()).hasSize(1);
        assertThat(entity.getBackgroundChecks()).hasSize(1);
    }
}
