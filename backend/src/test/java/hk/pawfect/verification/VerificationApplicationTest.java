package hk.pawfect.verification;

import hk.pawfect.shared.Actor;
import hk.pawfect.shared.IllegalTransitionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VerificationApplicationTest {

    static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");
    static final Actor IVY = Actor.sitter("ivy");
    static final Actor OTHER_SITTER = Actor.sitter("wing");
    static final Actor SAM = Actor.admin("sam");
    static final Actor LEE = Actor.admin("lee");
    static final Actor OWNER = Actor.owner("mei");
    static final List<Actor> EVERYONE = List.of(IVY, OTHER_SITTER, SAM, LEE, OWNER);

    static VerificationApplication submitted() {
        return VerificationApplication.submit("va-1", "ivy", both("hkid.pdf", "address.pdf"), NOW);
    }

    static List<VerificationDocument> both(String idFile, String addressFile) {
        return List.of(
                VerificationDocument.of(DocumentKind.GOVERNMENT_ID, idFile, "application/pdf", new byte[] {1}),
                VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, addressFile, "application/pdf", new byte[] {2}));
    }

    static VerificationApplication underReview() {
        VerificationApplication a = submitted();
        a.startReview(SAM, NOW);
        return a;
    }

    static VerificationApplication withCheck(BackgroundCheckMethod method) {
        VerificationApplication a = underReview();
        a.startBackgroundCheck(SAM, method, NOW);
        return a;
    }

    static VerificationApplication checkResult(boolean passed) {
        VerificationApplication a = withCheck(BackgroundCheckMethod.MANUAL);
        a.recordBackgroundCheckResult(SAM, passed, NOW);
        return a;
    }

    static VerificationApplication revisionRequested() {
        VerificationApplication a = underReview();
        a.requestRevision(SAM, "The address proof is cut off", LocalDate.of(2026, 11, 8), NOW);
        return a;
    }

    static VerificationApplication approved() {
        VerificationApplication a = checkResult(true);
        a.approve(SAM, NOW);
        return a;
    }

    static VerificationApplication rejected() {
        VerificationApplication a = underReview();
        a.reject(SAM, "The ID document has expired", LocalDate.of(2027, 5, 1), NOW);
        return a;
    }

    record Scenario(String name, Supplier<VerificationApplication> application) {
        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<Arguments> everyCombination() {
        List<Scenario> scenarios = List.of(
                new Scenario("submitted", VerificationApplicationTest::submitted),
                new Scenario("under review", VerificationApplicationTest::underReview),
                new Scenario("manual check pending", () -> withCheck(BackgroundCheckMethod.MANUAL)),
                new Scenario("provider check pending", () -> withCheck(BackgroundCheckMethod.PROVIDER)),
                new Scenario("check passed", () -> checkResult(true)),
                new Scenario("check failed", () -> checkResult(false)),
                new Scenario("revision requested", VerificationApplicationTest::revisionRequested),
                new Scenario("approved", VerificationApplicationTest::approved),
                new Scenario("rejected", VerificationApplicationTest::rejected));
        return scenarios.stream().flatMap(s -> EVERYONE.stream().flatMap(actor ->
                Arrays.stream(VerificationAction.values()).map(action -> Arguments.of(s, actor, action))));
    }

    @ParameterizedTest(name = "{0} / {1} / {2}")
    @MethodSource("everyCombination")
    void allowedActionsMatchWhatActuallySucceeds(Scenario scenario, Actor actor, VerificationAction action) {
        boolean listed = scenario.application().get().allowedActions(actor, NOW).contains(action);
        boolean succeeds = succeeds(scenario.application().get(), actor, action);

        assertThat(listed).as("listed in allowedActions").isEqualTo(succeeds);
    }

    private static boolean succeeds(VerificationApplication a, Actor actor, VerificationAction action) {
        try {
            switch (action) {
                case START_REVIEW -> a.startReview(actor, NOW);
                case START_BACKGROUND_CHECK -> a.startBackgroundCheck(actor, BackgroundCheckMethod.MANUAL, NOW);
                case RECORD_BACKGROUND_CHECK_RESULT -> a.recordBackgroundCheckResult(actor, true, NOW);
                case REQUEST_REVISION -> a.requestRevision(actor, "Please re-upload", null, NOW);
                case APPROVE -> a.approve(actor, NOW);
                case REJECT -> a.reject(actor, "Not eligible", null, NOW);
                case RESUBMIT -> a.resubmit(actor, List.of(VerificationDocument.of(
                        DocumentKind.PROOF_OF_ADDRESS, "address-v2.pdf", "application/pdf", new byte[] {3})), NOW);
            }
            return true;
        } catch (IllegalTransitionException e) {
            return false;
        }
    }

    @Test
    void startingAReviewClaimsTheApplicationForThatAdmin() {
        VerificationApplication a = underReview();

        assertThat(a.status()).isEqualTo(VerificationStatus.UNDER_REVIEW);
        assertThat(a.claimedBy()).isEqualTo("sam");
        assertThat(a.allowedActions(LEE, NOW)).isEmpty();
    }

    @Test
    void cannotApproveWithoutAPassedBackgroundCheck() {
        assertThatThrownBy(() -> underReview().approve(SAM, NOW)).isInstanceOf(IllegalTransitionException.class);
        assertThatThrownBy(() -> checkResult(false).approve(SAM, NOW)).isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void aFailedCheckLeavesTheDecisionToTheAdmin() {
        VerificationApplication a = checkResult(false);

        assertThat(a.status()).isEqualTo(VerificationStatus.UNDER_REVIEW);
        assertThat(a.allowedActions(SAM, NOW)).containsExactly(VerificationAction.START_BACKGROUND_CHECK,
                VerificationAction.REQUEST_REVISION, VerificationAction.REJECT);
    }

    @Test
    void approvalShowsTheSitterAsVerified() {
        VerificationApplication a = approved();

        assertThat(a.status()).isEqualTo(VerificationStatus.APPROVED);
        assertThat(a.approved()).isTrue();
        assertThat(a.allowedActions(SAM, NOW)).isEmpty();
    }

    @Test
    void resubmittingGoesBackToTheQueueUnclaimed() {
        VerificationApplication a = revisionRequested();

        a.resubmit(IVY, List.of(VerificationDocument.of(
                DocumentKind.PROOF_OF_ADDRESS, "address-v2.pdf", "application/pdf", new byte[] {3})), NOW);

        assertThat(a.status()).isEqualTo(VerificationStatus.SUBMITTED);
        assertThat(a.claimedBy()).isNull();
        assertThat(a.documents()).hasSize(2);
        assertThat(a.documents()).anyMatch(document -> document.fileName().equals("address-v2.pdf"));
        assertThat(a.documents()).anyMatch(document -> document.kind() == DocumentKind.GOVERNMENT_ID
                && document.fileName().equals("hkid.pdf"));
    }

    @Test
    void aProviderCheckIsCompletedByTheProviderNotTheAdmin() {
        VerificationApplication a = withCheck(BackgroundCheckMethod.PROVIDER);
        String checkId = a.latestBackgroundCheck().orElseThrow().id();

        assertThatThrownBy(() -> a.recordBackgroundCheckResult(SAM, true, NOW))
                .isInstanceOf(IllegalTransitionException.class);
        a.recordProviderResult(checkId, true, NOW);

        assertThat(a.latestBackgroundCheck().orElseThrow().status()).isEqualTo(BackgroundCheckStatus.PASSED);
    }

    @Test
    void decisionsNeedAReasonForTheSitter() {
        assertThatThrownBy(() -> underReview().reject(SAM, " ", null, NOW)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> underReview().requestRevision(SAM, "", null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theFirstSubmissionNeedsBothDocumentKinds() {
        assertThatThrownBy(() -> VerificationApplication.submit("va-1", "ivy", List.of(
                VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "hkid.pdf", "application/pdf", new byte[] {1})), NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
    }

    @Test
    void everyInvalidFirstSubmissionShapeIsRejected() {
        assertThatThrownBy(() -> VerificationApplication.submit("va-1", "ivy", null, NOW))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
        assertThatThrownBy(() -> VerificationApplication.submit("va-1", "ivy", List.of(
                VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", new byte[] {1}),
                VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "b.pdf", "application/pdf", new byte[] {1})), NOW))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
        assertThatThrownBy(() -> VerificationApplication.submit("va-1", "ivy", List.of(
                VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "a.pdf", "application/pdf", new byte[] {1}),
                VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "b.pdf", "application/pdf", new byte[] {1})), NOW))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
        assertThatThrownBy(() -> VerificationApplication.submit("va-1", "ivy",
                java.util.Arrays.asList(null, VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "b.pdf",
                        "application/pdf", new byte[] {1})), NOW))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
    }

    @Test
    void aTextFileIsRejected() {
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "notes.txt", "text/plain",
                "hello".getBytes()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(VerificationDocument.BAD_TYPE);
    }

    @Test
    void duplicateReplacementKindsAreRejected() {
        assertThatThrownBy(() -> revisionRequested().resubmit(IVY, List.of(
                VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "a.pdf", "application/pdf", new byte[] {1}),
                VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "b.pdf", "application/pdf", new byte[] {2})), NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Send each document kind once");
        assertThatThrownBy(() -> revisionRequested().resubmit(IVY,
                java.util.Arrays.asList((VerificationDocument) null), NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Send each document kind once");
    }

    @Test
    void providerResultRejectsAnUnknownCheck() {
        assertThatThrownBy(() -> withCheck(BackgroundCheckMethod.PROVIDER)
                .recordProviderResult("missing", true, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No provider check missing");
    }

    @Test
    void completedBackgroundChecksCannotBeRecordedTwice() {
        VerificationApplication application = withCheck(BackgroundCheckMethod.PROVIDER);
        String checkId = application.latestBackgroundCheck().orElseThrow().id();
        application.recordProviderResult(checkId, true, NOW);

        assertThatThrownBy(() -> application.recordProviderResult(
                checkId, false, NOW)).isInstanceOf(IllegalTransitionException.class);
        VerificationApplication another = withCheck(BackgroundCheckMethod.PROVIDER);
        String anotherCheckId = another.latestBackgroundCheck().orElseThrow().id();
        another.recordProviderResult(anotherCheckId, true, NOW);
        assertThatThrownBy(() -> another.recordProviderResult(
                anotherCheckId, true, NOW)).isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void reconstitutedApplicationsExposeStoredValues() {
        VerificationApplication application = VerificationApplication.reconstitute("va-2", "ivy",
                VerificationStatus.REJECTED, both("id.pdf", "address.pdf"), List.of(
                        BackgroundCheck.reconstitute("check-1", BackgroundCheckMethod.PROVIDER,
                                BackgroundCheckStatus.FAILED, NOW, NOW)),
                NOW, "sam", "note", LocalDate.of(2026, 11, 8), "reason",
                LocalDate.of(2027, 1, 1), NOW);

        assertThat(application.id()).isEqualTo("va-2");
        assertThat(application.sitterId()).isEqualTo("ivy");
        assertThat(application.status()).isEqualTo(VerificationStatus.REJECTED);
        assertThat(application.claimedBy()).isEqualTo("sam");
        assertThat(application.revisionNote()).isEqualTo("note");
        assertThat(application.revisionDeadline()).isEqualTo(LocalDate.of(2026, 11, 8));
        assertThat(application.rejectionReason()).isEqualTo("reason");
        assertThat(application.reapplyAfter()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(application.decidedAt()).isEqualTo(NOW);
        assertThat(application.latestBackgroundCheck().orElseThrow().status()).isEqualTo(BackgroundCheckStatus.FAILED);
    }

    @Test
    void aNewApplicationHasNoLatestBackgroundCheck() {
        assertThat(submitted().latestBackgroundCheck()).isEmpty();
    }

    @Test
    void situationIdentifiesPartiesAndTheClaimingAdmin() {
        VerificationApplication application = underReview();

        assertThat(new VerificationSituation(application, IVY, NOW).actorIsParty()).isTrue();
        assertThat(new VerificationSituation(application, OWNER, NOW).actorIsParty()).isFalse();
        assertThat(new VerificationSituation(application, SAM, NOW).actorIsParty()).isTrue();
        assertThat(new VerificationSituation(application, SAM, NOW).actorIsClaimingAdmin()).isTrue();
        assertThat(new VerificationSituation(application, LEE, NOW).actorIsClaimingAdmin()).isFalse();
    }
}
