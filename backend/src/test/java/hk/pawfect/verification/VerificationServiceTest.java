package hk.pawfect.verification;

import hk.pawfect.account.Account;
import hk.pawfect.account.AccountRepository;
import hk.pawfect.account.ActivatedSitters;
import hk.pawfect.profile.PetType;
import hk.pawfect.profile.SitterProfile;
import hk.pawfect.profile.SitterProfileRepository;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.ForbiddenException;
import hk.pawfect.shared.IllegalTransitionException;
import hk.pawfect.shared.Money;
import hk.pawfect.shared.Role;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Fifteen-plus cases for Submit Verification Documents and Verify Sitter Application. */
class VerificationServiceTest {

    static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");
    static final LocalDate TODAY = LocalDate.of(2026, 11, 1);
    static final Actor IVY = Actor.sitter("ivy");
    static final Actor WING = Actor.sitter("wing");
    static final Actor MEI = Actor.owner("mei");
    static final Actor SAM = Actor.admin("sam");
    static final Actor LEE = Actor.admin("lee");
    static final String BIO = "I look after dogs and cats in Tai Hang, including overnight stays and midday walks.";

    final MemoryAccounts accounts = new MemoryAccounts();
    final MemoryProfiles profiles = new MemoryProfiles();
    final MemoryApplications applications = new MemoryApplications();
    final VerificationService service = new VerificationService(applications, profiles, new ActivatedSitters(accounts));

    @Test
    void anOwnerCannotSubmitDocuments() {
        assertThatThrownBy(() -> service.submit(MEI, both(), NOW))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Only a pet sitter can do that");
        assertThat(applications.findAll()).isEmpty();
    }

    @Test
    void aSitterWithNoAccountCannotSubmit() {
        assertThatThrownBy(() -> service.submit(IVY, both(), NOW))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage(ActivatedSitters.REQUIRED);
    }

    @Test
    void anInactiveSitterCannotSubmit() {
        accounts.save(Account.reconstitute("ivy", "ivy@example.com", "Ivy Tsang", Role.SITTER, "hash", false));
        profiles.save(profile("ivy"));

        assertThatThrownBy(() -> service.submit(IVY, both(), NOW))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage(ActivatedSitters.REQUIRED);
    }

    @Test
    void submittingWithoutAProfileIsRefused() {
        accounts.save(Account.activated("ivy", "ivy@example.com", "Ivy Tsang", Role.SITTER, "hash"));

        assertThatThrownBy(() -> service.submit(IVY, both(), NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(VerificationService.PROFILE_REQUIRED);
    }

    @Test
    void bothDocumentsAreStoredAsSubmitted() {
        ready("ivy");

        VerificationApplication saved = service.submit(IVY, both(), NOW);

        assertThat(saved.status()).isEqualTo(VerificationStatus.SUBMITTED);
        assertThat(saved.sitterId()).isEqualTo("ivy");
        assertThat(saved.documents()).extracting(VerificationDocument::kind)
                .containsExactlyInAnyOrder(DocumentKind.GOVERNMENT_ID, DocumentKind.PROOF_OF_ADDRESS);
        assertThat(applications.findById(saved.id())).isPresent();
    }

    @Test
    void aJpgWithAGenericContentTypeIsAcceptedFromItsName() {
        ready("ivy");
        VerificationDocument jpg = VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "hkid.jpg",
                "application/octet-stream", new byte[] {1, 2});

        assertThat(jpg.mediaType()).isEqualTo("image/jpeg");
    }

    @Test
    void aTextFileIsRejectedAndNothingIsStored() {
        ready("ivy");

        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "notes.txt", "text/plain",
                "hello".getBytes()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(VerificationDocument.BAD_TYPE);
        assertThat(applications.findAll()).isEmpty();
    }

    @Test
    void anEmptyFileIsRejected() {
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "address.pdf",
                "application/pdf", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(VerificationDocument.EMPTY);
    }

    @Test
    void aFileOverTenMegabytesIsRejected() {
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "hkid.pdf", "application/pdf",
                new byte[VerificationDocument.MAX_BYTES + 1]))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(VerificationDocument.TOO_BIG);
    }

    @Test
    void documentNamesAndMediaTypesAreNormalizedAndContentIsDefensive() {
        VerificationDocument document = VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "  ID.JPG  ",
                "IMAGE/JPG; charset=binary", new byte[] {1, 2});
        byte[] content = document.content();
        content[0] = 9;

        assertThat(document.fileName()).isEqualTo("ID.JPG");
        assertThat(document.mediaType()).isEqualTo("image/jpeg");
        assertThat(document.content()).containsExactly(1, 2);
        assertThat(document.sizeBytes()).isEqualTo(2);
        assertThat(document).isEqualTo(document);
        assertThat(document).isEqualTo(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "ID.JPG",
                "image/jpeg", new byte[] {1, 2}));
        assertThat(document.hashCode()).isEqualTo(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "ID.JPG",
                "image/jpeg", new byte[] {1, 2}).hashCode());
        assertThat(document).isNotEqualTo(VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "ID.JPG",
                "image/jpeg", new byte[] {1, 2}));
        assertThat(document).isNotEqualTo(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "other.JPG",
                "image/jpeg", new byte[] {1, 2}));
        assertThat(document).isNotEqualTo(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "ID.JPG",
                "image/png", new byte[] {1, 2}));
        assertThat(document).isNotEqualTo(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "ID.JPG",
                "image/jpeg", new byte[] {2, 1}));
    }

    @Test
    void invalidDocumentMetadataIsRejected() {
        assertThatThrownBy(() -> VerificationDocument.of(null, "id.pdf", "application/pdf", new byte[] {1}))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, " ", "application/pdf",
                new byte[] {1})).hasMessage(VerificationDocument.NEEDS_NAME);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "id.bin", null, new byte[] {1}))
                .hasMessage(VerificationDocument.BAD_TYPE);
        assertThatThrownBy(() -> VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "id.pdf", "application/pdf",
                null)).hasMessage(VerificationDocument.EMPTY);
    }

    @Test
    void supportedDocumentTypesCanComeFromContentTypeOrExtension() {
        assertThat(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "id.bin", "application/pdf", new byte[] {1})
                .mediaType()).isEqualTo("application/pdf");
        assertThat(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "id.png", null, new byte[] {1})
                .mediaType()).isEqualTo("image/png");
        assertThat(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "id.jpeg", "image/jpeg; charset=utf-8",
                new byte[] {1}).mediaType()).isEqualTo("image/jpeg");
        assertThat(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "id.pdf", " image/jpg ",
                new byte[] {1}).mediaType()).isEqualTo("image/jpeg");
    }

    @Test
    void oneDocumentIsNotEnoughToSubmit() {
        ready("ivy");

        assertThatThrownBy(() -> service.submit(IVY, List.of(idDocument("hkid.pdf")), NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
    }

    @Test
    void aSecondApplicationWhileTheFirstIsOpenIsRefused() {
        ready("ivy");
        service.submit(IVY, both(), NOW);

        assertThatThrownBy(() -> service.submit(IVY, both(), NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(VerificationService.ALREADY_APPLIED);
        assertThat(applications.findBySitter("ivy")).hasSize(1);
    }

    @Test
    void reapplyingBeforeTheDeadlineIsRefusedWithTheDate() {
        VerificationApplication rejected = reject(TODAY.plusDays(7));

        assertThatThrownBy(() -> service.submit(IVY, both(), NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("You can apply again after " + rejected.reapplyAfter());
    }

    @Test
    void reapplyingOnTheDeadlineIsAllowed() {
        reject(TODAY);

        VerificationApplication again = service.submit(IVY, both(), NOW);

        assertThat(again.status()).isEqualTo(VerificationStatus.SUBMITTED);
        assertThat(applications.findBySitter("ivy")).hasSize(2);
    }

    @Test
    void aRejectionWithNoDateLetsTheSitterApplyAgain() {
        reject(null);

        assertThat(service.submit(IVY, both(), NOW).status()).isEqualTo(VerificationStatus.SUBMITTED);
    }

    @Test
    void anUnknownApplicationCannotBeReviewed() {
        assertThatThrownBy(() -> service.startReview(SAM, "missing", NOW))
                .isInstanceOf(VerificationNotFoundException.class)
                .hasMessage("No verification application missing");
    }

    @Test
    void anAdminCanReadAnApplicationButOtherActorsCannot() {
        VerificationApplication submitted = submitReady();

        assertThat(service.get(SAM, submitted.id())).isSameAs(submitted);
        assertThatThrownBy(() -> service.get(MEI, submitted.id()))
                .isInstanceOf(VerificationNotFoundException.class);
        assertThat(service.document(IVY, submitted.id(), DocumentKind.GOVERNMENT_ID).fileName())
                .isEqualTo("hkid.pdf");
        assertThatThrownBy(() -> service.document(IVY, submitted.id(), null))
                .isInstanceOf(VerificationNotFoundException.class);
    }

    @Test
    void anotherSitterCannotReplaceTheDocuments() {
        accounts.save(Account.activated("wing", "wing@example.com", "Wing Chan", Role.SITTER, "hash"));
        VerificationApplication revision = revision();

        assertThatThrownBy(() -> service.resubmit(WING, revision.id(), List.of(address("address-v2.pdf")), NOW))
                .isInstanceOf(IllegalTransitionException.class);
        assertThat(applications.findById(revision.id()).orElseThrow().status())
                .isEqualTo(VerificationStatus.REVISION_REQUESTED);
    }

    @Test
    void resubmittingWithNoFileIsRefused() {
        String id = revision().id();

        assertThatThrownBy(() -> service.resubmit(IVY, id, List.of(), NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(VerificationApplication.ONE_REPLACEMENT);
    }

    @Test
    void resubmittingOneFileReturnsTheCaseToTheQueueUnclaimed() {
        VerificationApplication revision = revision();

        VerificationApplication again = service.resubmit(IVY, revision.id(), List.of(address("address-v2.pdf")), NOW);

        assertThat(again.status()).isEqualTo(VerificationStatus.SUBMITTED);
        assertThat(again.claimedBy()).isNull();
        assertThat(again.documents()).anyMatch(document -> document.fileName().equals("hkid.pdf"));
        assertThat(again.documents()).anyMatch(document -> document.fileName().equals("address-v2.pdf"));
    }

    @Test
    void aSitterCannotClaimTheReview() {
        VerificationApplication submitted = submitReady();

        assertThatThrownBy(() -> service.startReview(IVY, submitted.id(), NOW))
                .isInstanceOf(IllegalTransitionException.class);
        assertThat(applications.findById(submitted.id()).orElseThrow().status()).isEqualTo(VerificationStatus.SUBMITTED);
    }

    @Test
    void onlyTheAdminWhoClaimedTheCaseCanDecideIt() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();
        service.startBackgroundCheck(SAM, id, BackgroundCheckMethod.MANUAL, NOW);
        service.recordBackgroundCheckResult(SAM, id, true, NOW);

        assertThat(applications.findById(id).orElseThrow().claimedBy()).isEqualTo("sam");
        assertThatThrownBy(() -> service.approve(LEE, id, NOW)).isInstanceOf(IllegalTransitionException.class);
        assertThat(service.approve(SAM, id, NOW).approved()).isTrue();
    }

    @Test
    void approvalBeforeAPassedBackgroundCheckIsRefused() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();

        assertThatThrownBy(() -> service.approve(SAM, id, NOW)).isInstanceOf(IllegalTransitionException.class);
        assertThat(applications.findById(id).orElseThrow().status()).isEqualTo(VerificationStatus.UNDER_REVIEW);
    }

    @Test
    void aFailedBackgroundCheckDoesNotRejectTheApplication() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();
        service.startBackgroundCheck(SAM, id, BackgroundCheckMethod.MANUAL, NOW);

        VerificationApplication recorded = service.recordBackgroundCheckResult(SAM, id, false, NOW);

        assertThat(recorded.status()).isEqualTo(VerificationStatus.UNDER_REVIEW);
        assertThat(recorded.latestBackgroundCheck().orElseThrow().status()).isEqualTo(BackgroundCheckStatus.FAILED);
        assertThatThrownBy(() -> service.approve(SAM, id, NOW)).isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void anAdminCannotRecordTheResultOfAProviderCheck() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();
        service.startBackgroundCheck(SAM, id, BackgroundCheckMethod.PROVIDER, NOW);

        assertThatThrownBy(() -> service.recordBackgroundCheckResult(SAM, id, true, NOW))
                .isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void onlyAnAdminCanRecordAProviderResultAndItCanBeFailed() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();
        service.startBackgroundCheck(SAM, id, BackgroundCheckMethod.PROVIDER, NOW);

        assertThatThrownBy(() -> service.recordProviderResult(IVY, id, true, NOW))
                .isInstanceOf(ForbiddenException.class);
        VerificationApplication result = service.recordProviderResult(SAM, id, false, NOW);

        assertThat(result.latestBackgroundCheck().orElseThrow().status()).isEqualTo(BackgroundCheckStatus.FAILED);
    }

    @Test
    void aPassedCheckLetsTheAdminVerifyTheSitter() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();
        service.startBackgroundCheck(SAM, id, BackgroundCheckMethod.MANUAL, NOW);
        service.recordBackgroundCheckResult(SAM, id, true, NOW);

        VerificationApplication approved = service.approve(SAM, id, NOW);

        assertThat(approved.status()).isEqualTo(VerificationStatus.APPROVED);
        assertThat(approved.approved()).isTrue();
        assertThat(approved.decidedAt()).isEqualTo(NOW);
    }

    @Test
    void aBlankRevisionNoteIsRefused() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();

        assertThatThrownBy(() -> service.requestRevision(SAM, id, "  ", TODAY.plusDays(7), NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A revision request needs a note for the sitter");
    }

    @Test
    void aBlankRejectionReasonIsRefused() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();

        assertThatThrownBy(() -> service.reject(SAM, id, "", null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A rejection needs a reason for the sitter");
    }

    @Test
    void requestingARevisionStoresTheNoteAndDeadline() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();

        VerificationApplication revision = service.requestRevision(SAM, id, "The address proof is cut off",
                TODAY.plusDays(7), NOW);

        assertThat(revision.status()).isEqualTo(VerificationStatus.REVISION_REQUESTED);
        assertThat(revision.revisionNote()).isEqualTo("The address proof is cut off");
        assertThat(revision.revisionDeadline()).isEqualTo(TODAY.plusDays(7));
    }

    private VerificationApplication submitReady() {
        ready("ivy");
        return service.submit(IVY, both(), NOW);
    }

    private VerificationApplication revision() {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();
        return service.requestRevision(SAM, id, "Please re-upload the address proof", TODAY.plusDays(7), NOW);
    }

    private VerificationApplication reject(LocalDate reapplyAfter) {
        String id = service.startReview(SAM, submitReady().id(), NOW).id();
        return service.reject(SAM, id, "The ID document has expired", reapplyAfter, NOW);
    }

    private void ready(String sitterId) {
        accounts.save(Account.activated(sitterId, sitterId + "@example.com", "Ivy Tsang", Role.SITTER, "hash"));
        profiles.save(profile(sitterId));
    }

    private static SitterProfile profile(String sitterId) {
        return SitterProfile.of(sitterId, "tai-hang", BIO, List.of("Overnight stays"), List.of(PetType.DOG),
                Money.hkd(8_000), 5);
    }

    private static List<VerificationDocument> both() {
        return List.of(idDocument("hkid.pdf"), address("address.pdf"));
    }

    private static VerificationDocument idDocument(String name) {
        return VerificationDocument.of(DocumentKind.GOVERNMENT_ID, name, "application/pdf", new byte[] {1, 2, 3, 4});
    }

    private static VerificationDocument address(String name) {
        return VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, name, "application/pdf", new byte[] {5, 6, 7});
    }

    static final class MemoryAccounts implements AccountRepository {
        private final Map<String, Account> byId = new HashMap<>();

        @Override
        public Account save(Account account) {
            byId.put(account.id(), account);
            return account;
        }

        @Override
        public Optional<Account> findById(String id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<Account> findByEmail(String email) {
            String normalized = Account.normalizeEmail(email);
            return byId.values().stream().filter(account -> account.email().equals(normalized)).findFirst();
        }
    }

    static final class MemoryProfiles implements SitterProfileRepository {
        private final Map<String, SitterProfile> bySitter = new HashMap<>();

        @Override
        public SitterProfile save(SitterProfile profile) {
            bySitter.put(profile.sitterId(), profile);
            return profile;
        }

        @Override
        public Optional<SitterProfile> findBySitterId(String sitterId) {
            return Optional.ofNullable(bySitter.get(sitterId));
        }
    }

    static final class MemoryApplications implements VerificationRepository {
        private final Map<String, VerificationApplication> byId = new HashMap<>();

        @Override
        public VerificationApplication save(VerificationApplication application) {
            byId.put(application.id(), application);
            return application;
        }

        @Override
        public Optional<VerificationApplication> findById(String id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public List<VerificationApplication> findAll() {
            return byId.values().stream().sorted(Comparator.comparing(VerificationApplication::submittedAt)).toList();
        }

        @Override
        public List<VerificationApplication> findBySitter(String sitterId) {
            return new ArrayList<>(byId.values().stream().filter(application -> application.sitterId().equals(sitterId)).toList());
        }
    }
}
