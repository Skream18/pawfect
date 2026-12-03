package hk.pawfect.verification;

import hk.pawfect.shared.Actor;
import hk.pawfect.verification.persistence.JpaVerificationRepository;
import hk.pawfect.verification.persistence.VerificationApplicationMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** The file bytes have to survive a save, because the API view deliberately leaves them out. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({VerificationApplicationMapper.class, JpaVerificationRepository.class})
class VerificationRepositoryTest {

    static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");
    static final byte[] ID_BYTES = {1, 2, 3, 4};
    static final byte[] ADDRESS_BYTES = {9, 8, 7};

    @Autowired
    private VerificationRepository repository;

    @Test
    void roundTripsDocumentsAndTheBackgroundCheck() {
        VerificationApplication original = VerificationApplication.submit("va-round-trip", "ivy",
                java.util.List.of(
                        VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "hkid.pdf", "application/pdf", ID_BYTES),
                        VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "address.png", "image/png", ADDRESS_BYTES)),
                NOW);
        original.startReview(Actor.admin("sam"), NOW);
        original.startBackgroundCheck(Actor.admin("sam"), BackgroundCheckMethod.MANUAL, NOW);
        original.recordBackgroundCheckResult(Actor.admin("sam"), true, NOW);
        repository.save(original);

        VerificationApplication loaded = repository.findById(original.id()).orElseThrow();

        assertThat(loaded.status()).isEqualTo(VerificationStatus.UNDER_REVIEW);
        assertThat(loaded.claimedBy()).isEqualTo("sam");
        assertThat(loaded.latestBackgroundCheck().orElseThrow().status()).isEqualTo(BackgroundCheckStatus.PASSED);
        VerificationDocument id = loaded.documents().stream()
                .filter(document -> document.kind() == DocumentKind.GOVERNMENT_ID)
                .findFirst().orElseThrow();
        VerificationDocument address = loaded.documents().stream()
                .filter(document -> document.kind() == DocumentKind.PROOF_OF_ADDRESS)
                .findFirst().orElseThrow();
        assertThat(Arrays.equals(id.content(), ID_BYTES)).isTrue();
        assertThat(Arrays.equals(address.content(), ADDRESS_BYTES)).isTrue();
    }

    @Test
    void asksWhetherASitterHasAppliedWithoutLoadingTheFiles() {
        assertThat(repository.existsBySitter("nobody-has-applied")).isFalse();

        repository.save(VerificationApplication.submit("va-exists", "exists-sitter",
                java.util.List.of(
                        VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "hkid.pdf", "application/pdf", ID_BYTES),
                        VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "address.png", "image/png", ADDRESS_BYTES)),
                NOW));

        assertThat(repository.existsBySitter("exists-sitter")).isTrue();
        assertThat(repository.findBySitter("exists-sitter")).singleElement()
                .satisfies(found -> assertThat(found.documents()).hasSize(2));
        assertThat(repository.findAll()).extracting(VerificationApplication::id).contains("va-exists");
    }
}
