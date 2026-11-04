package hk.pawfect.auth.otp;

public enum OtpStatus {
    /** Sent and still usable. At most one per email and purpose. */
    ACTIVE,
    /** The right code was entered; a short-lived ticket now allows the next step (password, account details). */
    VERIFIED,
    /** The ticket was used: the account was created or the password was changed. */
    COMPLETED,
    /** Replaced by a newer code. */
    SUPERSEDED,
    /** Too many wrong guesses. */
    LOCKED,
    /** Its time ran out before it was used. */
    EXPIRED
}
