package hk.pawfect.verification;

import hk.pawfect.account.ActivatedSitters;
import hk.pawfect.profile.SitterProfileRepository;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.ForbiddenException;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Submit Verification Documents and Verify Sitter Application. The state rules stay on the application. */
@Service
public class VerificationService {

    public static final String PROFILE_REQUIRED = "Complete your sitter profile before submitting documents";
    public static final String ALREADY_APPLIED = "You already have a verification application";

    private final VerificationRepository applications;
    private final SitterProfileRepository profiles;
    private final ActivatedSitters sitters;

    public VerificationService(VerificationRepository applications, SitterProfileRepository profiles,
                               ActivatedSitters sitters) {
        this.applications = applications;
        this.profiles = profiles;
        this.sitters = sitters;
    }

    @Transactional(readOnly = true)
    public VerificationApplication get(Actor actor, String id) {
        VerificationApplication application = load(id);
        if (actor.role() != Role.ADMIN && !actor.is(Role.SITTER, application.sitterId())) {
            throw new VerificationNotFoundException(id);
        }
        return application;
    }

    @Transactional(readOnly = true)
    public VerificationDocument document(Actor actor, String id, DocumentKind kind) {
        return get(actor, id).documents().stream()
                .filter(document -> document.kind() == kind)
                .findFirst()
                .orElseThrow(() -> new VerificationNotFoundException(id));
    }

    @Transactional
    public VerificationApplication submit(Actor actor, List<VerificationDocument> documents, Instant now) {
        sitters.require(actor);
        if (profiles.findBySitterId(actor.userId()).isEmpty()) {
            throw new IllegalStateException(PROFILE_REQUIRED);
        }
        for (VerificationApplication existing : applications.findBySitter(actor.userId())) {
            if (canApplyAgain(existing, now)) continue;
            if (existing.status() == VerificationStatus.REJECTED && existing.reapplyAfter() != null) {
                throw new IllegalStateException("You can apply again after " + existing.reapplyAfter());
            }
            throw new IllegalStateException(ALREADY_APPLIED);
        }
        return applications.save(VerificationApplication.submit(UUID.randomUUID().toString(), actor.userId(),
                documents, now));
    }

    @Transactional
    public VerificationApplication resubmit(Actor actor, String id, List<VerificationDocument> replacements, Instant now) {
        sitters.require(actor);
        VerificationApplication application = load(id);
        application.resubmit(actor, replacements, now);
        return applications.save(application);
    }

    @Transactional
    public VerificationApplication startReview(Actor actor, String id, Instant now) {
        VerificationApplication application = load(id);
        application.startReview(actor, now);
        return applications.save(application);
    }

    @Transactional
    public VerificationApplication startBackgroundCheck(Actor actor, String id, BackgroundCheckMethod method, Instant now) {
        VerificationApplication application = load(id);
        application.startBackgroundCheck(actor, method, now);
        return applications.save(application);
    }

    @Transactional
    public VerificationApplication recordBackgroundCheckResult(Actor actor, String id, boolean passed, Instant now) {
        VerificationApplication application = load(id);
        application.recordBackgroundCheckResult(actor, passed, now);
        return applications.save(application);
    }

    @Transactional
    public VerificationApplication requestRevision(Actor actor, String id, String note, LocalDate deadline, Instant now) {
        VerificationApplication application = load(id);
        application.requestRevision(actor, note, deadline, now);
        return applications.save(application);
    }

    @Transactional
    public VerificationApplication approve(Actor actor, String id, Instant now) {
        VerificationApplication application = load(id);
        application.approve(actor, now);
        return applications.save(application);
    }

    /** The demo stand-in for a background-check provider calling back. */
    @Transactional
    public VerificationApplication recordProviderResult(Actor actor, String id, boolean passed, Instant now) {
        if (actor.role() != Role.ADMIN) {
            throw new ForbiddenException("Only an admin can record a provider result");
        }
        VerificationApplication application = load(id);
        BackgroundCheck check = application.latestBackgroundCheck()
                .filter(latest -> latest.method() == BackgroundCheckMethod.PROVIDER
                        && latest.status() == BackgroundCheckStatus.PENDING)
                .orElseThrow(() -> new IllegalStateException("There is no provider check waiting for a result"));
        application.recordProviderResult(check.id(), passed, now);
        return applications.save(application);
    }

    @Transactional
    public VerificationApplication reject(Actor actor, String id, String reason, LocalDate reapplyAfter, Instant now) {
        VerificationApplication application = load(id);
        application.reject(actor, reason, reapplyAfter, now);
        return applications.save(application);
    }

    private VerificationApplication load(String id) {
        return applications.findById(id).orElseThrow(() -> new VerificationNotFoundException(id));
    }

    /** A rejected sitter may apply again once the reapply date, if any, has arrived. */
    private static boolean canApplyAgain(VerificationApplication application, Instant now) {
        if (application.status() != VerificationStatus.REJECTED) return false;
        LocalDate today = LocalDate.ofInstant(now, HongKong.ZONE);
        return application.reapplyAfter() == null || !today.isBefore(application.reapplyAfter());
    }
}
