package hk.pawfect.verification;

import hk.pawfect.shared.Actor;
import hk.pawfect.statemachine.Rule;
import hk.pawfect.statemachine.StateMachine;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** State Pattern context (report §4.3.5 B) for a sitter's verification application. */
public final class VerificationApplication {

    public static final String BOTH_DOCUMENTS = "Submit both a government ID and a proof of address";
    public static final String ONE_REPLACEMENT = "Resubmitting needs at least one document";

    private final String id;
    private final String sitterId;
    private final List<VerificationDocument> documents = new ArrayList<>();
    private final List<BackgroundCheck> backgroundChecks = new ArrayList<>();

    private VerificationState state = VerificationState.of(VerificationStatus.SUBMITTED);
    private Instant submittedAt;
    private String claimedBy;
    private String revisionNote;
    private LocalDate revisionDeadline;
    private String rejectionReason;
    private LocalDate reapplyAfter;
    private Instant decidedAt;

    private VerificationApplication(String id, String sitterId) {
        this.id = Objects.requireNonNull(id);
        this.sitterId = Objects.requireNonNull(sitterId);
    }

    /** Submit Verification Documents (report §3.2.2). Both document kinds are required. */
    public static VerificationApplication submit(String id, String sitterId, List<VerificationDocument> documents,
                                                 Instant now) {
        VerificationApplication application = new VerificationApplication(id, sitterId);
        application.requireBoth(documents);
        application.documents.addAll(documents);
        application.submittedAt = now;
        return application;
    }

    /** Stored values go straight onto the fields. Files were checked when they were first accepted. */
    public static VerificationApplication reconstitute(String id, String sitterId, VerificationStatus status,
                                                       List<VerificationDocument> documents,
                                                       List<BackgroundCheck> backgroundChecks, Instant submittedAt,
                                                       String claimedBy, String revisionNote, LocalDate revisionDeadline,
                                                       String rejectionReason, LocalDate reapplyAfter, Instant decidedAt) {
        VerificationApplication application = new VerificationApplication(id, sitterId);
        application.state = VerificationState.of(status);
        application.documents.addAll(documents);
        application.backgroundChecks.addAll(backgroundChecks);
        application.submittedAt = submittedAt;
        application.claimedBy = claimedBy;
        application.revisionNote = revisionNote;
        application.revisionDeadline = revisionDeadline;
        application.rejectionReason = rejectionReason;
        application.reapplyAfter = reapplyAfter;
        application.decidedAt = decidedAt;
        return application;
    }

    public List<VerificationAction> allowedActions(Actor actor, Instant now) {
        return StateMachine.allowedActions(state.rules(), new VerificationSituation(this, actor, now));
    }

    public void startReview(Actor admin, Instant now) {
        transition(VerificationAction.START_REVIEW, admin, now);
        claimedBy = admin.userId();
    }

    public BackgroundCheck startBackgroundCheck(Actor admin, BackgroundCheckMethod method, Instant now) {
        transition(VerificationAction.START_BACKGROUND_CHECK, admin, now);
        BackgroundCheck check = new BackgroundCheck(method, now);
        backgroundChecks.add(check);
        return check;
    }

    /** An admin records the outcome of a manual check. */
    public void recordBackgroundCheckResult(Actor admin, boolean passed, Instant now) {
        transition(VerificationAction.RECORD_BACKGROUND_CHECK_RESULT, admin, now);
        latestBackgroundCheck().orElseThrow().record(passed, now);
    }

    /** A background-check provider reports back. Stubbed until a provider is integrated. */
    public void recordProviderResult(String checkId, boolean passed, Instant now) {
        BackgroundCheck check = backgroundChecks.stream()
                .filter(c -> c.id().equals(checkId) && c.method() == BackgroundCheckMethod.PROVIDER)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No provider check " + checkId));
        check.record(passed, now);
    }

    public void requestRevision(Actor admin, String note, LocalDate deadline, Instant now) {
        requireText(note, "A revision request needs a note for the sitter");
        transition(VerificationAction.REQUEST_REVISION, admin, now);
        revisionNote = note;
        revisionDeadline = deadline;
    }

    public void approve(Actor admin, Instant now) {
        transition(VerificationAction.APPROVE, admin, now);
        decidedAt = now;
    }

    public void reject(Actor admin, String reason, LocalDate reapplyAfter, Instant now) {
        requireText(reason, "A rejection needs a reason for the sitter");
        transition(VerificationAction.REJECT, admin, now);
        rejectionReason = reason;
        this.reapplyAfter = reapplyAfter;
        decidedAt = now;
    }

    /** The sitter answers a revision request; the application goes back into the queue, unclaimed. */
    public void resubmit(Actor sitter, List<VerificationDocument> replacements, Instant now) {
        if (replacements == null || replacements.isEmpty()) {
            throw new IllegalArgumentException(ONE_REPLACEMENT);
        }
        Set<DocumentKind> seen = EnumSet.noneOf(DocumentKind.class);
        for (VerificationDocument document : replacements) {
            if (document == null || !seen.add(document.kind())) {
                throw new IllegalArgumentException("Send each document kind once");
            }
        }
        transition(VerificationAction.RESUBMIT, sitter, now);
        for (VerificationDocument document : replacements) {
            documents.removeIf(existing -> existing.kind() == document.kind());
            documents.add(document);
        }
        submittedAt = now;
        claimedBy = null;
    }

    public Optional<BackgroundCheck> latestBackgroundCheck() {
        return backgroundChecks.isEmpty() ? Optional.empty() : Optional.of(backgroundChecks.getLast());
    }

    private void transition(VerificationAction action, Actor actor, Instant now) {
        Rule<VerificationSituation, VerificationAction, VerificationStatus> rule = StateMachine.require(
                state.rules(), new VerificationSituation(this, actor, now), action, status());
        rule.targetState().ifPresent(next -> state = VerificationState.of(next));
    }

    private void requireBoth(List<VerificationDocument> submitted) {
        if (submitted == null || submitted.size() != 2) throw new IllegalArgumentException(BOTH_DOCUMENTS);
        Set<DocumentKind> kinds = EnumSet.noneOf(DocumentKind.class);
        for (VerificationDocument document : submitted) {
            if (document == null || !kinds.add(document.kind())) throw new IllegalArgumentException(BOTH_DOCUMENTS);
        }
        if (!kinds.containsAll(EnumSet.allOf(DocumentKind.class))) {
            throw new IllegalArgumentException(BOTH_DOCUMENTS);
        }
    }

    private static void requireText(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
    }

    public String id() {
        return id;
    }

    public String sitterId() {
        return sitterId;
    }

    public VerificationStatus status() {
        return state.status();
    }

    public List<VerificationDocument> documents() {
        return Collections.unmodifiableList(documents);
    }

    public List<BackgroundCheck> backgroundChecks() {
        return Collections.unmodifiableList(backgroundChecks);
    }

    public Instant submittedAt() {
        return submittedAt;
    }

    public String claimedBy() {
        return claimedBy;
    }

    public String revisionNote() {
        return revisionNote;
    }

    public LocalDate revisionDeadline() {
        return revisionDeadline;
    }

    public String rejectionReason() {
        return rejectionReason;
    }

    public LocalDate reapplyAfter() {
        return reapplyAfter;
    }

    public Instant decidedAt() {
        return decidedAt;
    }

    /** Owners see an approved sitter as "Verified"; there is no separate verified state. */
    public boolean approved() {
        return status() == VerificationStatus.APPROVED;
    }
}
