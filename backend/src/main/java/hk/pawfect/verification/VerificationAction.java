package hk.pawfect.verification;

/** Declaration order is the order actions are listed in the API. */
public enum VerificationAction {
    START_REVIEW,
    START_BACKGROUND_CHECK,
    RECORD_BACKGROUND_CHECK_RESULT,
    REQUEST_REVISION,
    APPROVE,
    REJECT,
    RESUBMIT
}
