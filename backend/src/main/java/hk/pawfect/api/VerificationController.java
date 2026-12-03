package hk.pawfect.api;

import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Role;
import hk.pawfect.verification.BackgroundCheckMethod;
import hk.pawfect.verification.DocumentKind;
import hk.pawfect.verification.VerificationApplication;
import hk.pawfect.verification.VerificationDocument;
import hk.pawfect.verification.VerificationRepository;
import hk.pawfect.verification.VerificationService;
import hk.pawfect.verification.VerificationStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/verification-applications")
public class VerificationController {

    private final VerificationRepository repository;
    private final VerificationService service;
    private final ActorResolver actors;
    private final Clock clock;

    public VerificationController(VerificationRepository repository, VerificationService service, ActorResolver actors,
                                  Clock clock) {
        this.repository = repository;
        this.service = service;
        this.actors = actors;
        this.clock = clock;
    }

    @GetMapping
    @Operation(operationId = "listVerificationApplications",
            summary = "All applications for admins; a sitter's own applications for sitters")
    public List<VerificationApplicationView> list(
            @RequestParam(defaultValue = "false") boolean pending,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        return applicationsFor(actor).stream()
                .filter(application -> visibleTo(application, actor))
                .filter(application -> !pending || isPending(application))
                .map(application -> VerificationApplicationView.of(application, actor, now))
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getVerificationApplication")
    public VerificationApplicationView get(
            @PathVariable String id,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        return VerificationApplicationView.of(service.get(actor, id), actor, clock.instant());
    }

    @GetMapping("/{id}/documents/{kind}")
    @Operation(operationId = "openVerificationDocument", summary = "The stored file, for the sitter or a reviewing admin")
    public ResponseEntity<byte[]> document(
            @PathVariable String id,
            @PathVariable DocumentKind kind,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        VerificationDocument document = service.document(actors.parse(actorHeader), id, kind);
        String filename = document.fileName().replace("\"", "");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                .body(document.content());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(operationId = "submitVerificationDocuments", summary = "Submit Verification Documents")
    public VerificationApplicationView submit(
            @RequestPart("governmentId") MultipartFile governmentId,
            @RequestPart("proofOfAddress") MultipartFile proofOfAddress,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        VerificationApplication application = service.submit(actor, List.of(
                UploadedDocuments.required(DocumentKind.GOVERNMENT_ID, governmentId),
                UploadedDocuments.required(DocumentKind.PROOF_OF_ADDRESS, proofOfAddress)), clock.instant());
        return VerificationApplicationView.of(application, actor, clock.instant());
    }

    @PostMapping(value = "/{id}/resubmit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(operationId = "resubmitVerificationDocuments", summary = "Replace one or both documents after a revision request")
    public VerificationApplicationView resubmit(
            @PathVariable String id,
            @RequestPart(value = "governmentId", required = false) MultipartFile governmentId,
            @RequestPart(value = "proofOfAddress", required = false) MultipartFile proofOfAddress,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        VerificationApplication application = service.resubmit(actor, id,
                UploadedDocuments.replacements(governmentId, proofOfAddress), clock.instant());
        return VerificationApplicationView.of(application, actor, clock.instant());
    }

    @PostMapping("/{id}/start-review")
    @Operation(operationId = "startVerificationReview", summary = "Claim a submitted application")
    public VerificationApplicationView startReview(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, (actor, now) -> service.startReview(actor, id, now));
    }

    @PostMapping("/{id}/background-check")
    @Operation(operationId = "startBackgroundCheck")
    public VerificationApplicationView startBackgroundCheck(
            @PathVariable String id,
            @RequestBody BackgroundCheckRequest request,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        if (request.method() == null) throw new IllegalArgumentException("Choose a background check method");
        return act(id, actorHeader, (actor, now) -> service.startBackgroundCheck(actor, id, request.method(), now));
    }

    @PostMapping("/{id}/background-check/result")
    @Operation(operationId = "recordBackgroundCheckResult")
    public VerificationApplicationView recordBackgroundCheckResult(
            @PathVariable String id,
            @RequestBody BackgroundCheckResultRequest request,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        if (request.passed() == null) throw new IllegalArgumentException("Say whether the background check passed");
        return act(id, actorHeader, (actor, now) -> service.recordBackgroundCheckResult(actor, id, request.passed(), now));
    }

    @PostMapping("/{id}/background-check/provider-result")
    @Operation(operationId = "recordProviderBackgroundCheckResult",
            summary = "Demo stand-in for the background-check provider calling back")
    public VerificationApplicationView recordProviderResult(
            @PathVariable String id,
            @RequestBody BackgroundCheckResultRequest request,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        if (request.passed() == null) throw new IllegalArgumentException("Say whether the background check passed");
        return act(id, actorHeader, (actor, now) -> service.recordProviderResult(actor, id, request.passed(), now));
    }

    @PostMapping("/{id}/request-revision")
    @Operation(operationId = "requestVerificationRevision", summary = "Request Revision")
    public VerificationApplicationView requestRevision(
            @PathVariable String id,
            @RequestBody RevisionRequest request,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, (actor, now) -> service.requestRevision(actor, id, request.note(), request.deadline(), now));
    }

    @PostMapping("/{id}/approve")
    @Operation(operationId = "approveVerification", summary = "Approve Documents")
    public VerificationApplicationView approve(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, (actor, now) -> service.approve(actor, id, now));
    }

    @PostMapping("/{id}/reject")
    @Operation(operationId = "rejectVerification", summary = "Verification Failed")
    public VerificationApplicationView reject(
            @PathVariable String id,
            @RequestBody RejectionRequest request,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, (actor, now) -> service.reject(actor, id, request.reason(), request.reapplyAfter(), now));
    }

    private VerificationApplicationView act(String id, String actorHeader, Action action) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        return VerificationApplicationView.of(action.run(actor, now), actor, now);
    }

    /** Only what the actor may see: a sitter's own applications are fetched by sitter, not by loading everyone's. */
    private List<VerificationApplication> applicationsFor(Actor actor) {
        return switch (actor.role()) {
            case ADMIN -> repository.findAll();
            case SITTER -> repository.findBySitter(actor.userId());
            case OWNER -> List.of();
        };
    }

    private static boolean visibleTo(VerificationApplication application, Actor actor) {
        return actor.role() == Role.ADMIN || actor.is(Role.SITTER, application.sitterId());
    }

    /** Pending Review: submitted and waiting, or claimed and still under review. */
    private static boolean isPending(VerificationApplication application) {
        return application.status() == VerificationStatus.SUBMITTED
                || application.status() == VerificationStatus.UNDER_REVIEW;
    }

    @FunctionalInterface
    private interface Action {
        VerificationApplication run(Actor actor, Instant now);
    }

    public record BackgroundCheckRequest(BackgroundCheckMethod method) {
    }

    public record BackgroundCheckResultRequest(Boolean passed) {
    }

    public record RevisionRequest(String note, LocalDate deadline) {
    }

    public record RejectionRequest(String reason, LocalDate reapplyAfter) {
    }
}
