package hk.pawfect.verification;

import hk.pawfect.statemachine.Rule;

import java.util.List;
import java.util.function.Predicate;

import static hk.pawfect.shared.Role.ADMIN;
import static hk.pawfect.shared.Role.SITTER;

/**
 * State Pattern (report §4.3.5 B): each application status declares the moves allowed from it.
 * Approval needs a passed background check; a failed check doesn't reject on its own.
 */
public enum VerificationState {

    SUBMITTED_STATE(VerificationStatus.SUBMITTED, List.of(
            Rule.to(VerificationAction.START_REVIEW, ADMIN, Guards.ALWAYS, VerificationStatus.UNDER_REVIEW))),

    UNDER_REVIEW_STATE(VerificationStatus.UNDER_REVIEW, List.of(
            Rule.stay(VerificationAction.START_BACKGROUND_CHECK, ADMIN, Guards.CLAIMANT.and(Guards.NO_PENDING_CHECK)),
            Rule.stay(VerificationAction.RECORD_BACKGROUND_CHECK_RESULT, ADMIN,
                    Guards.CLAIMANT.and(Guards.PENDING_MANUAL_CHECK)),
            Rule.to(VerificationAction.REQUEST_REVISION, ADMIN, Guards.CLAIMANT, VerificationStatus.REVISION_REQUESTED),
            Rule.to(VerificationAction.APPROVE, ADMIN, Guards.CLAIMANT.and(Guards.LATEST_CHECK_PASSED),
                    VerificationStatus.APPROVED),
            Rule.to(VerificationAction.REJECT, ADMIN, Guards.CLAIMANT, VerificationStatus.REJECTED))),

    REVISION_REQUESTED_STATE(VerificationStatus.REVISION_REQUESTED, List.of(
            Rule.to(VerificationAction.RESUBMIT, SITTER, Guards.ALWAYS, VerificationStatus.SUBMITTED))),

    APPROVED_STATE(VerificationStatus.APPROVED, List.of()),

    REJECTED_STATE(VerificationStatus.REJECTED, List.of());

    private final VerificationStatus status;
    private final List<Rule<VerificationSituation, VerificationAction, VerificationStatus>> rules;

    VerificationState(VerificationStatus status,
                      List<Rule<VerificationSituation, VerificationAction, VerificationStatus>> rules) {
        this.status = status;
        this.rules = rules;
    }

    public VerificationStatus status() {
        return status;
    }

    public List<Rule<VerificationSituation, VerificationAction, VerificationStatus>> rules() {
        return rules;
    }

    public static VerificationState of(VerificationStatus status) {
        return switch (status) {
            case SUBMITTED -> SUBMITTED_STATE;
            case UNDER_REVIEW -> UNDER_REVIEW_STATE;
            case REVISION_REQUESTED -> REVISION_REQUESTED_STATE;
            case APPROVED -> APPROVED_STATE;
            case REJECTED -> REJECTED_STATE;
        };
    }

    private static final class Guards {
        static final Predicate<VerificationSituation> ALWAYS = s -> true;
        static final Predicate<VerificationSituation> CLAIMANT = VerificationSituation::actorIsClaimingAdmin;
        static final Predicate<VerificationSituation> NO_PENDING_CHECK = s -> s.application().latestBackgroundCheck()
                .map(check -> check.status() != BackgroundCheckStatus.PENDING)
                .orElse(true);
        static final Predicate<VerificationSituation> PENDING_MANUAL_CHECK = s -> s.application().latestBackgroundCheck()
                .map(check -> check.status() == BackgroundCheckStatus.PENDING
                        && check.method() == BackgroundCheckMethod.MANUAL)
                .orElse(false);
        static final Predicate<VerificationSituation> LATEST_CHECK_PASSED = s -> s.application().latestBackgroundCheck()
                .map(check -> check.status() == BackgroundCheckStatus.PASSED)
                .orElse(false);
    }
}
