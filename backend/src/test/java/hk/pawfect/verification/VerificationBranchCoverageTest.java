package hk.pawfect.verification;

import hk.pawfect.account.Account;
import hk.pawfect.account.ActivatedSitters;
import hk.pawfect.profile.PetType;
import hk.pawfect.profile.SitterProfile;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.ForbiddenException;
import hk.pawfect.shared.IllegalTransitionException;
import hk.pawfect.shared.Money;
import hk.pawfect.shared.Role;
import hk.pawfect.verification.VerificationServiceTest.MemoryAccounts;
import hk.pawfect.verification.VerificationServiceTest.MemoryApplications;
import hk.pawfect.verification.VerificationServiceTest.MemoryProfiles;
import hk.pawfect.verification.persistence.BackgroundCheckEmbeddable;
import hk.pawfect.verification.persistence.VerificationDocumentEmbeddable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The rejection paths and equality rules the happy-path verification tests never reach. */
class VerificationBranchCoverageTest {

    static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");
    static final Actor IVY = Actor.sitter("ivy");
    static final Actor SAM = Actor.admin("sam");
    static final Actor LEE = Actor.admin("lee");
    static final Actor MEI = Actor.owner("mei");
    static final String BIO = "I look after dogs and cats in Tai Hang, including overnight stays and midday walks.";

    // ---- VerificationDocument -------------------------------------------------------------------------------

    @Test
    void aDocumentNeedsAKindNameBytesAndAKnownType() {
        byte[] bytes = {1, 2};
        assertThatThrownBy(() -> VerificationDocument.of(null, "a.pdf", "application/pdf", bytes))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, null, "application/pdf", bytes))
                .hasMessage(VerificationDocument.NEEDS_NAME);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "  ", "application/pdf", bytes))
                .hasMessage(VerificationDocument.NEEDS_NAME);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", null))
                .hasMessage(VerificationDocument.EMPTY);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", new byte[0]))
                .hasMessage(VerificationDocument.EMPTY);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf",
                new byte[VerificationDocument.MAX_BYTES + 1]))
                .hasMessage(VerificationDocument.TOO_BIG);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "a.exe", "application/zip", bytes))
                .hasMessage(VerificationDocument.BAD_TYPE);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "a.exe", null, bytes))
                .hasMessage(VerificationDocument.BAD_TYPE);
    }

    @Test
    void aFileOfExactlyTheLimitIsAccepted() {
        VerificationDocument document = VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "big.pdf",
                "application/pdf", new byte[VerificationDocument.MAX_BYTES]);

        assertThat(document.sizeBytes()).isEqualTo(VerificationDocument.MAX_BYTES);
    }

    @Test
    void theTypeComesFromTheDeclaredHeaderOrFailingThatTheExtension() {
        byte[] bytes = {1};
        assertThat(type("a.bin", "IMAGE/JPG", bytes)).isEqualTo("image/jpeg");
        assertThat(type("a.bin", "image/png; charset=binary", bytes)).isEqualTo("image/png");
        assertThat(type("scan.PDF", "application/octet-stream", bytes)).isEqualTo("application/pdf");
        assertThat(type("scan.jpg", null, bytes)).isEqualTo("image/jpeg");
        assertThat(type("scan.jpeg", "", bytes)).isEqualTo("image/jpeg");
        assertThat(type("scan.png", "text/plain", bytes)).isEqualTo("image/png");
        assertThat(type("  scan.pdf  ", "application/pdf", bytes)).isEqualTo("application/pdf");
    }

    @Test
    void aStoredDocumentWithNoBytesComesBackEmptyAndBytesAreCopied() {
        VerificationDocument empty = VerificationDocument.reconstitute(DocumentKind.PROOF_OF_ADDRESS, "a.pdf",
                "application/pdf", null);
        assertThat(empty.sizeBytes()).isZero();

        byte[] source = {1, 2, 3};
        VerificationDocument copy = VerificationDocument.reconstitute(DocumentKind.PROOF_OF_ADDRESS, "a.pdf",
                "application/pdf", source);
        source[0] = 9;
        assertThat(copy.content()).containsExactly(1, 2, 3);
        copy.content()[0] = 9;
        assertThat(copy.content()).containsExactly(1, 2, 3);
    }

    @Test
    void documentsAreEqualWhenEveryFieldMatches() {
        VerificationDocument base = doc(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", (byte) 1);

        assertThat(base).isEqualTo(base)
                .isEqualTo(doc(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", (byte) 1))
                .hasSameHashCodeAs(doc(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", (byte) 1))
                .isNotEqualTo(doc(DocumentKind.PROOF_OF_ADDRESS, "a.pdf", "application/pdf", (byte) 1))
                .isNotEqualTo(doc(DocumentKind.GOVERNMENT_ID, "b.pdf", "application/pdf", (byte) 1))
                .isNotEqualTo(doc(DocumentKind.GOVERNMENT_ID, "a.png", "image/png", (byte) 1))
                .isNotEqualTo(doc(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", (byte) 2))
                .isNotEqualTo("a.pdf")
                .isNotEqualTo(null);
    }

    // ---- Embeddables ----------------------------------------------------------------------------------------

    @Test
    void storedDocumentRowsCompareByContent() {
        VerificationDocumentEmbeddable base = new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID, "a.pdf",
                "application/pdf", new byte[] {1});

        assertThat(base).isEqualTo(base)
                .isEqualTo(new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", new byte[] {1}))
                .hasSameHashCodeAs(new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", new byte[] {1}))
                .isNotEqualTo(new VerificationDocumentEmbeddable(DocumentKind.PROOF_OF_ADDRESS, "a.pdf", "application/pdf", new byte[] {1}))
                .isNotEqualTo(new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID, "b.pdf", "application/pdf", new byte[] {1}))
                .isNotEqualTo(new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID, "a.pdf", "image/png", new byte[] {1}))
                .isNotEqualTo(new VerificationDocumentEmbeddable(DocumentKind.GOVERNMENT_ID, "a.pdf", "application/pdf", new byte[] {2}))
                .isNotEqualTo("a.pdf");
        assertThat(base.kind()).isEqualTo(DocumentKind.GOVERNMENT_ID);
        assertThat(base.fileName()).isEqualTo("a.pdf");
        assertThat(base.mediaType()).isEqualTo("application/pdf");
        assertThat(base.content()).containsExactly(1);
    }

    @Test
    void storedCheckRowsCompareByEveryField() {
        Instant later = NOW.plusSeconds(60);
        BackgroundCheckEmbeddable base = check("c1", BackgroundCheckMethod.MANUAL, BackgroundCheckStatus.PENDING, NOW, null);

        assertThat(base).isEqualTo(base)
                .isEqualTo(check("c1", BackgroundCheckMethod.MANUAL, BackgroundCheckStatus.PENDING, NOW, null))
                .hasSameHashCodeAs(check("c1", BackgroundCheckMethod.MANUAL, BackgroundCheckStatus.PENDING, NOW, null))
                .isNotEqualTo(check("c2", BackgroundCheckMethod.MANUAL, BackgroundCheckStatus.PENDING, NOW, null))
                .isNotEqualTo(check("c1", BackgroundCheckMethod.PROVIDER, BackgroundCheckStatus.PENDING, NOW, null))
                .isNotEqualTo(check("c1", BackgroundCheckMethod.MANUAL, BackgroundCheckStatus.PASSED, NOW, null))
                .isNotEqualTo(check("c1", BackgroundCheckMethod.MANUAL, BackgroundCheckStatus.PENDING, later, null))
                .isNotEqualTo(check("c1", BackgroundCheckMethod.MANUAL, BackgroundCheckStatus.PENDING, NOW, later))
                .isNotEqualTo("c1");
        assertThat(base.id()).isEqualTo("c1");
        assertThat(base.method()).isEqualTo(BackgroundCheckMethod.MANUAL);
        assertThat(base.status()).isEqualTo(BackgroundCheckStatus.PENDING);
        assertThat(base.startedAt()).isEqualTo(NOW);
        assertThat(base.completedAt()).isNull();
    }

    // ---- BackgroundCheck ------------------------------------------------------------------------------------

    @Test
    void aCheckCanOnlyBeRecordedOnce() {
        BackgroundCheck passed = BackgroundCheck.reconstitute("c1", BackgroundCheckMethod.MANUAL,
                BackgroundCheckStatus.PASSED, NOW, NOW);

        assertThatThrownBy(() -> passed.record(true, NOW)).isInstanceOf(IllegalTransitionException.class);
        assertThatThrownBy(() -> passed.record(false, NOW)).isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void aCheckNeedsAnIdMethodAndStart() {
        assertThatThrownBy(() -> BackgroundCheck.reconstitute(null, BackgroundCheckMethod.MANUAL,
                BackgroundCheckStatus.PENDING, NOW, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> BackgroundCheck.reconstitute("c", null, BackgroundCheckStatus.PENDING, NOW, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> BackgroundCheck.reconstitute("c", BackgroundCheckMethod.MANUAL,
                BackgroundCheckStatus.PENDING, null, null)).isInstanceOf(NullPointerException.class);
    }

    // ---- VerificationApplication ----------------------------------------------------------------------------

    @Test
    void submittingNeedsExactlyOneOfEachKind() {
        VerificationDocument id = doc(DocumentKind.GOVERNMENT_ID, "id.pdf", "application/pdf", (byte) 1);
        VerificationDocument address = doc(DocumentKind.PROOF_OF_ADDRESS, "ad.pdf", "application/pdf", (byte) 2);
        List<VerificationDocument> withNull = new ArrayList<>(Arrays.asList(id, null));

        assertThatThrownBy(() -> VerificationApplication.submit("va", "ivy", null, NOW))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
        assertThatThrownBy(() -> VerificationApplication.submit("va", "ivy", List.of(id), NOW))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
        assertThatThrownBy(() -> VerificationApplication.submit("va", "ivy", List.of(id, id), NOW))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
        assertThatThrownBy(() -> VerificationApplication.submit("va", "ivy", withNull, NOW))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
        assertThat(VerificationApplication.submit("va", "ivy", List.of(address, id), NOW).documents()).hasSize(2);
    }

    @Test
    void anApplicationNeedsAnIdAndASitter() {
        List<VerificationDocument> both = both();
        assertThatThrownBy(() -> VerificationApplication.submit(null, "ivy", both, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> VerificationApplication.submit("va", null, both, NOW))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void resubmittingNeedsAtLeastOneDistinctReplacement() {
        VerificationApplication application = revisionRequested();
        VerificationDocument id = doc(DocumentKind.GOVERNMENT_ID, "new.pdf", "application/pdf", (byte) 5);
        List<VerificationDocument> withNull = new ArrayList<>(Arrays.asList(id, null));

        assertThatThrownBy(() -> application.resubmit(IVY, null, NOW)).hasMessage(VerificationApplication.ONE_REPLACEMENT);
        assertThatThrownBy(() -> application.resubmit(IVY, List.of(), NOW)).hasMessage(VerificationApplication.ONE_REPLACEMENT);
        assertThatThrownBy(() -> application.resubmit(IVY, List.of(id, id), NOW)).hasMessage("Send each document kind once");
        assertThatThrownBy(() -> application.resubmit(IVY, withNull, NOW)).hasMessage("Send each document kind once");
        assertThat(application.status()).isEqualTo(VerificationStatus.REVISION_REQUESTED);

        application.resubmit(IVY, List.of(id), NOW);
        assertThat(application.status()).isEqualTo(VerificationStatus.SUBMITTED);
        assertThat(application.claimedBy()).isNull();
        assertThat(application.documents()).hasSize(2).contains(id);
    }

    @Test
    void aRevisionAndARejectionNeedAWrittenReason() {
        VerificationApplication application = underReview();

        assertThatThrownBy(() -> application.requestRevision(SAM, null, null, NOW)).hasMessageContaining("note");
        assertThatThrownBy(() -> application.requestRevision(SAM, "  ", null, NOW)).hasMessageContaining("note");
        assertThatThrownBy(() -> application.reject(SAM, null, null, NOW)).hasMessageContaining("reason");
        assertThatThrownBy(() -> application.reject(SAM, " ", null, NOW)).hasMessageContaining("reason");
        assertThat(application.status()).isEqualTo(VerificationStatus.UNDER_REVIEW);
    }

    @Test
    void aProviderResultMustNameAPendingProviderCheck() {
        VerificationApplication manual = underReview();
        BackgroundCheck manualCheck = manual.startBackgroundCheck(SAM, BackgroundCheckMethod.MANUAL, NOW);

        assertThatThrownBy(() -> manual.recordProviderResult("nope", true, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> manual.recordProviderResult(manualCheck.id(), true, NOW))
                .isInstanceOf(IllegalArgumentException.class);

        VerificationApplication provider = underReview();
        BackgroundCheck providerCheck = provider.startBackgroundCheck(SAM, BackgroundCheckMethod.PROVIDER, NOW);
        provider.recordProviderResult(providerCheck.id(), false, NOW);
        assertThat(providerCheck.status()).isEqualTo(BackgroundCheckStatus.FAILED);
        assertThatThrownBy(() -> provider.recordProviderResult(providerCheck.id(), true, NOW))
                .isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void theLatestCheckIsTheMostRecentOne() {
        VerificationApplication application = underReview();
        assertThat(application.latestBackgroundCheck()).isEmpty();

        application.startBackgroundCheck(SAM, BackgroundCheckMethod.MANUAL, NOW);
        application.recordBackgroundCheckResult(SAM, false, NOW);
        BackgroundCheck second = application.startBackgroundCheck(SAM, BackgroundCheckMethod.PROVIDER, NOW);

        assertThat(application.latestBackgroundCheck()).containsSame(second);
        assertThat(application.backgroundChecks()).hasSize(2);
    }

    @Test
    void ownersSeeNoActionsAndOnlyTheClaimingAdminKeepsReviewing() {
        VerificationApplication application = underReview();

        assertThat(application.allowedActions(MEI, NOW)).isEmpty();
        assertThat(application.allowedActions(Actor.sitter("wing"), NOW)).isEmpty();
        assertThat(application.allowedActions(SAM, NOW)).isNotEmpty();
        assertThat(application.allowedActions(LEE, NOW)).isEmpty();
        assertThat(new VerificationSituation(application, MEI, NOW).actorIsParty()).isFalse();
        assertThat(new VerificationSituation(application, IVY, NOW).actorIsParty()).isTrue();
        assertThat(new VerificationSituation(application, Actor.sitter("wing"), NOW).actorIsParty()).isFalse();
        assertThat(new VerificationSituation(application, LEE, NOW).actorIsParty()).isTrue();
        assertThat(new VerificationSituation(application, SAM, NOW).actorIsClaimingAdmin()).isTrue();
        assertThat(new VerificationSituation(application, LEE, NOW).actorIsClaimingAdmin()).isFalse();
    }

    // ---- VerificationService --------------------------------------------------------------------------------

    @Test
    void anOwnerCannotReadSomeoneElsesApplicationButAnAdminAndTheSitterCan() {
        Fixture f = new Fixture();
        VerificationApplication saved = f.service.submit(IVY, both(), NOW);

        assertThat(f.service.get(SAM, saved.id())).isSameAs(saved);
        assertThat(f.service.get(IVY, saved.id())).isSameAs(saved);
        assertThatThrownBy(() -> f.service.get(MEI, saved.id())).isInstanceOf(VerificationNotFoundException.class);
        assertThatThrownBy(() -> f.service.get(Actor.sitter("wing"), saved.id()))
                .isInstanceOf(VerificationNotFoundException.class);
        assertThatThrownBy(() -> f.service.get(SAM, "missing")).isInstanceOf(VerificationNotFoundException.class);
    }

    @Test
    void aDocumentIsFoundByKindOrReportedMissing() {
        Fixture f = new Fixture();
        VerificationApplication saved = f.service.submit(IVY, both(), NOW);

        assertThat(f.service.document(IVY, saved.id(), DocumentKind.GOVERNMENT_ID).fileName()).isEqualTo("id.pdf");
        assertThat(f.service.document(SAM, saved.id(), DocumentKind.PROOF_OF_ADDRESS).fileName()).isEqualTo("address.pdf");

        VerificationApplication noAddress = VerificationApplication.reconstitute("va-x", "ivy", VerificationStatus.SUBMITTED,
                List.of(both().getFirst()), List.of(), NOW, null, null, null, null, null, null);
        f.applications.save(noAddress);
        assertThatThrownBy(() -> f.service.document(IVY, "va-x", DocumentKind.PROOF_OF_ADDRESS))
                .isInstanceOf(VerificationNotFoundException.class);
    }

    @Test
    void aRejectedSitterMayApplyAgainOnlyAfterTheReapplyDate() {
        Fixture f = new Fixture();
        f.applications.save(rejected("va-old", LocalDate.of(2026, 11, 20)));

        assertThatThrownBy(() -> f.service.submit(IVY, both(), NOW))
                .hasMessage("You can apply again after 2026-11-20");

        Fixture open = new Fixture();
        open.applications.save(rejected("va-old", null));
        assertThat(open.service.submit(IVY, both(), NOW).status()).isEqualTo(VerificationStatus.SUBMITTED);

        Fixture due = new Fixture();
        due.applications.save(rejected("va-old", LocalDate.of(2026, 11, 1)));
        assertThat(due.service.submit(IVY, both(), NOW).status()).isEqualTo(VerificationStatus.SUBMITTED);
    }

    @Test
    void anApplicationInProgressOrApprovedBlocksAnotherOne() {
        Fixture f = new Fixture();
        f.service.submit(IVY, both(), NOW);

        assertThatThrownBy(() -> f.service.submit(IVY, both(), NOW)).hasMessage(VerificationService.ALREADY_APPLIED);
    }

    @Test
    void aRejectionWithoutAReapplyDateStillBlocksWhileOtherStatesDo() {
        Fixture f = new Fixture();
        f.applications.save(VerificationApplication.reconstitute("va-appr", "ivy", VerificationStatus.APPROVED,
                both(), List.of(), NOW, "sam", null, null, null, null, NOW));

        assertThatThrownBy(() -> f.service.submit(IVY, both(), NOW)).hasMessage(VerificationService.ALREADY_APPLIED);
    }

    @Test
    void theProviderCallbackNeedsAnAdminAndAPendingProviderCheck() {
        Fixture f = new Fixture();
        VerificationApplication saved = f.service.submit(IVY, both(), NOW);
        f.service.startReview(SAM, saved.id(), NOW);

        assertThatThrownBy(() -> f.service.recordProviderResult(IVY, saved.id(), true, NOW))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> f.service.recordProviderResult(SAM, saved.id(), true, NOW))
                .hasMessage("There is no provider check waiting for a result");

        f.service.startBackgroundCheck(SAM, saved.id(), BackgroundCheckMethod.MANUAL, NOW);
        assertThatThrownBy(() -> f.service.recordProviderResult(SAM, saved.id(), true, NOW))
                .hasMessage("There is no provider check waiting for a result");
    }

    @Test
    void aProviderCheckThatAlreadyReportedCannotReportAgain() {
        Fixture f = new Fixture();
        VerificationApplication saved = f.service.submit(IVY, both(), NOW);
        f.service.startReview(SAM, saved.id(), NOW);
        f.service.startBackgroundCheck(SAM, saved.id(), BackgroundCheckMethod.PROVIDER, NOW);

        VerificationApplication done = f.service.recordProviderResult(SAM, saved.id(), true, NOW);

        assertThat(done.latestBackgroundCheck().orElseThrow().status()).isEqualTo(BackgroundCheckStatus.PASSED);
        assertThatThrownBy(() -> f.service.recordProviderResult(SAM, saved.id(), true, NOW))
                .hasMessage("There is no provider check waiting for a result");
    }

    @Test
    void theWholeReviewWalksThroughTheService() {
        Fixture f = new Fixture();
        VerificationApplication saved = f.service.submit(IVY, both(), NOW);
        f.service.startReview(SAM, saved.id(), NOW);
        f.service.startBackgroundCheck(SAM, saved.id(), BackgroundCheckMethod.MANUAL, NOW);
        f.service.recordBackgroundCheckResult(SAM, saved.id(), true, NOW);

        assertThat(f.service.approve(SAM, saved.id(), NOW).approved()).isTrue();
    }

    @Test
    void revisionResubmitAndRejectionGoThroughTheService() {
        Fixture f = new Fixture();
        VerificationApplication saved = f.service.submit(IVY, both(), NOW);
        f.service.startReview(SAM, saved.id(), NOW);
        f.service.requestRevision(SAM, saved.id(), "Address proof is cut off", LocalDate.of(2026, 11, 8), NOW);

        VerificationApplication resubmitted = f.service.resubmit(IVY, saved.id(),
                List.of(doc(DocumentKind.PROOF_OF_ADDRESS, "new.pdf", "application/pdf", (byte) 7)), NOW);
        assertThat(resubmitted.status()).isEqualTo(VerificationStatus.SUBMITTED);

        f.service.startReview(LEE, saved.id(), NOW);
        VerificationApplication rejected = f.service.reject(LEE, saved.id(), "Documents do not match",
                LocalDate.of(2026, 12, 1), NOW);
        assertThat(rejected.status()).isEqualTo(VerificationStatus.REJECTED);
        assertThatThrownBy(() -> f.service.resubmit(MEI, saved.id(), both(), NOW)).isInstanceOf(ForbiddenException.class);
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    static final class Fixture {
        final MemoryAccounts accounts = new MemoryAccounts();
        final MemoryProfiles profiles = new MemoryProfiles();
        final MemoryApplications applications = new MemoryApplications();
        final VerificationService service = new VerificationService(applications, profiles, new ActivatedSitters(accounts));

        Fixture() {
            accounts.save(Account.activated("ivy", "ivy@example.com", "Ivy Tsang", Role.SITTER, "hash"));
            profiles.save(SitterProfile.of("ivy", "tai-hang", BIO, List.of("Walks"), List.of(PetType.DOG),
                    Money.hkd(8_000), 5));
        }
    }

    private static String type(String fileName, String mediaType, byte[] bytes) {
        return VerificationDocument.of(DocumentKind.GOVERNMENT_ID, fileName, mediaType, bytes).mediaType();
    }

    private static VerificationDocument doc(DocumentKind kind, String name, String type, byte content) {
        return VerificationDocument.of(kind, name, type, new byte[] {content});
    }

    private static List<VerificationDocument> both() {
        return List.of(doc(DocumentKind.GOVERNMENT_ID, "id.pdf", "application/pdf", (byte) 1),
                doc(DocumentKind.PROOF_OF_ADDRESS, "address.pdf", "application/pdf", (byte) 2));
    }

    private static VerificationApplication underReview() {
        VerificationApplication application = VerificationApplication.submit("va-1", "ivy", both(), NOW);
        application.startReview(SAM, NOW);
        return application;
    }

    private static VerificationApplication revisionRequested() {
        VerificationApplication application = underReview();
        application.requestRevision(SAM, "The address proof is cut off", LocalDate.of(2026, 11, 8), NOW);
        return application;
    }

    private static VerificationApplication rejected(String id, LocalDate reapplyAfter) {
        return VerificationApplication.reconstitute(id, "ivy", VerificationStatus.REJECTED, both(), List.of(), NOW,
                "sam", null, null, "No match", reapplyAfter, NOW);
    }

    private static BackgroundCheckEmbeddable check(String id, BackgroundCheckMethod method, BackgroundCheckStatus status,
                                                   Instant started, Instant completed) {
        return new BackgroundCheckEmbeddable(id, method, status, started, completed);
    }
}
