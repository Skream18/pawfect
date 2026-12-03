package hk.pawfect.api;

import hk.pawfect.shared.Actor;
import hk.pawfect.verification.BackgroundCheckMethod;
import hk.pawfect.verification.DocumentKind;
import hk.pawfect.verification.VerificationApplication;
import hk.pawfect.verification.VerificationDocument;
import hk.pawfect.verification.VerificationRepository;
import hk.pawfect.verification.VerificationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Controller guards and upload parsing that the end-to-end verification test does not reach. */
class VerificationControllerBranchTest {

    static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");
    static final String ADMIN = "ADMIN:sam";
    static final String IVY = "SITTER:ivy";
    static final String WING = "SITTER:wing";
    static final String MEI = "OWNER:mei";

    final VerificationRepository repository = mock(VerificationRepository.class);
    final VerificationService service = mock(VerificationService.class);
    final VerificationController controller = new VerificationController(repository, service, new ActorResolver(),
            Clock.fixed(NOW, ZoneOffset.UTC));

    // ---- listing --------------------------------------------------------------------------------------------

    @Test
    void anAdminSeesEveryApplicationAndPendingKeepsOnlyOpenOnes() {
        VerificationApplication submitted = application("va-1", "ivy", hk.pawfect.verification.VerificationStatus.SUBMITTED);
        VerificationApplication review = application("va-2", "wing", hk.pawfect.verification.VerificationStatus.UNDER_REVIEW);
        VerificationApplication approved = application("va-3", "ivy", hk.pawfect.verification.VerificationStatus.APPROVED);
        when(repository.findAll()).thenReturn(List.of(submitted, review, approved));

        assertThat(controller.list(false, ADMIN)).extracting(VerificationApplicationView::id)
                .containsExactly("va-1", "va-2", "va-3");
        assertThat(controller.list(true, ADMIN)).extracting(VerificationApplicationView::id)
                .containsExactly("va-1", "va-2");
    }

    @Test
    void aSitterSeesOnlyTheirOwnAndAnOwnerSeesNone() {
        VerificationApplication mine = application("va-1", "ivy", hk.pawfect.verification.VerificationStatus.SUBMITTED);
        VerificationApplication theirs = application("va-2", "wing", hk.pawfect.verification.VerificationStatus.SUBMITTED);
        when(repository.findAll()).thenReturn(List.of(mine, theirs));
        when(repository.findBySitter("ivy")).thenReturn(List.of(mine));
        when(repository.findBySitter("wing")).thenReturn(List.of(theirs));

        assertThat(controller.list(false, IVY)).extracting(VerificationApplicationView::id).containsExactly("va-1");
        assertThat(controller.list(false, WING)).extracting(VerificationApplicationView::id).containsExactly("va-2");
        assertThat(controller.list(false, MEI)).isEmpty();
        // Loading everyone's applications is for admins only.
        org.mockito.Mockito.verify(repository, org.mockito.Mockito.never()).findAll();
    }

    // ---- documents ------------------------------------------------------------------------------------------

    @Test
    void anOpenedDocumentKeepsItsTypeAndStripsQuotesFromTheFileName() {
        VerificationDocument document = VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "my \"id\".pdf",
                "application/pdf", new byte[] {1, 2});
        when(service.document(any(Actor.class), eq("va-1"), eq(DocumentKind.GOVERNMENT_ID))).thenReturn(document);

        ResponseEntity<byte[]> response = controller.document("va-1", DocumentKind.GOVERNMENT_ID, IVY);

        assertThat(response.getBody()).containsExactly(1, 2);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).isEqualTo("inline; filename=\"my id.pdf\"");
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo("application/pdf");
    }

    // ---- request bodies -------------------------------------------------------------------------------------

    @Test
    void aBackgroundCheckNeedsAMethod() {
        assertThatThrownBy(() -> controller.startBackgroundCheck("va-1",
                new VerificationController.BackgroundCheckRequest(null), ADMIN))
                .hasMessage("Choose a background check method");

        VerificationApplication application = application("va-1", "ivy", hk.pawfect.verification.VerificationStatus.UNDER_REVIEW);
        when(service.startBackgroundCheck(any(Actor.class), eq("va-1"), eq(BackgroundCheckMethod.MANUAL), any()))
                .thenReturn(application);
        assertThat(controller.startBackgroundCheck("va-1",
                new VerificationController.BackgroundCheckRequest(BackgroundCheckMethod.MANUAL), ADMIN).id())
                .isEqualTo("va-1");
    }

    @Test
    void aCheckResultNeedsAVerdictFromAnAdminOrTheProvider() {
        VerificationController.BackgroundCheckResultRequest none = new VerificationController.BackgroundCheckResultRequest(null);
        VerificationController.BackgroundCheckResultRequest pass = new VerificationController.BackgroundCheckResultRequest(true);
        VerificationApplication application = application("va-1", "ivy", hk.pawfect.verification.VerificationStatus.UNDER_REVIEW);
        when(service.recordBackgroundCheckResult(any(Actor.class), eq("va-1"), eq(true), any())).thenReturn(application);
        when(service.recordProviderResult(any(Actor.class), eq("va-1"), eq(true), any())).thenReturn(application);

        assertThatThrownBy(() -> controller.recordBackgroundCheckResult("va-1", none, ADMIN))
                .hasMessage("Say whether the background check passed");
        assertThatThrownBy(() -> controller.recordProviderResult("va-1", none, ADMIN))
                .hasMessage("Say whether the background check passed");
        assertThat(controller.recordBackgroundCheckResult("va-1", pass, ADMIN).id()).isEqualTo("va-1");
        assertThat(controller.recordProviderResult("va-1", pass, ADMIN).id()).isEqualTo("va-1");
    }

    // ---- uploads --------------------------------------------------------------------------------------------

    @Test
    void aRequiredUploadMustBePresentAndNotEmpty() {
        assertThatThrownBy(() -> UploadedDocuments.required(DocumentKind.GOVERNMENT_ID, null))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
        assertThatThrownBy(() -> UploadedDocuments.required(DocumentKind.GOVERNMENT_ID, file("governmentId", "a.pdf", new byte[0])))
                .hasMessage(VerificationApplication.BOTH_DOCUMENTS);
        assertThat(UploadedDocuments.required(DocumentKind.GOVERNMENT_ID, file("governmentId", "a.pdf", new byte[] {1}))
                .kind()).isEqualTo(DocumentKind.GOVERNMENT_ID);
    }

    @Test
    void replacementsSkipMissingOrEmptyFiles() {
        MultipartFile id = file("governmentId", "id.pdf", new byte[] {1});
        MultipartFile address = file("proofOfAddress", "ad.pdf", new byte[] {2});
        MultipartFile empty = file("governmentId", "empty.pdf", new byte[0]);

        assertThat(UploadedDocuments.replacements(null, null)).isEmpty();
        assertThat(UploadedDocuments.replacements(empty, empty)).isEmpty();
        assertThat(UploadedDocuments.replacements(id, null)).extracting(VerificationDocument::kind)
                .containsExactly(DocumentKind.GOVERNMENT_ID);
        assertThat(UploadedDocuments.replacements(null, address)).extracting(VerificationDocument::kind)
                .containsExactly(DocumentKind.PROOF_OF_ADDRESS);
        assertThat(UploadedDocuments.replacements(id, address)).extracting(VerificationDocument::kind)
                .containsExactly(DocumentKind.GOVERNMENT_ID, DocumentKind.PROOF_OF_ADDRESS);
        assertThat(UploadedDocuments.replacements(empty, address)).hasSize(1);
        assertThat(UploadedDocuments.replacements(id, empty)).hasSize(1);
    }

    @Test
    void anUnreadableUploadBecomesAnUncheckedError() {
        MultipartFile broken = new MockMultipartFile("governmentId", "id.pdf", "application/pdf", new byte[] {1}) {
            @Override
            public byte[] getBytes() throws IOException {
                throw new IOException("disk gone");
            }

            @Override
            public InputStream getInputStream() throws IOException {
                throw new IOException("disk gone");
            }
        };

        assertThatThrownBy(() -> UploadedDocuments.required(DocumentKind.GOVERNMENT_ID, broken))
                .isInstanceOf(UncheckedIOException.class)
                .hasMessage("Could not read the uploaded file");
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    private static MultipartFile file(String part, String name, byte[] bytes) {
        return new MockMultipartFile(part, name, "application/pdf", bytes);
    }

    private static VerificationApplication application(String id, String sitterId,
                                                       hk.pawfect.verification.VerificationStatus status) {
        return VerificationApplication.reconstitute(id, sitterId, status,
                List.of(VerificationDocument.of(DocumentKind.GOVERNMENT_ID, "id.pdf", "application/pdf", new byte[] {1}),
                        VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, "ad.pdf", "application/pdf", new byte[] {2})),
                List.of(), NOW, null, null, null, null, null, null);
    }
}
