package hk.pawfect.auth.otp;

/** What a one-time code is for. A code issued for one purpose never works for the other. */
public enum OtpPurpose {
    /** Prove the email before creating an account (then choose a name and password). */
    REGISTER,
    /** Prove the email before choosing a new password ("Forgot password?"). */
    RESET_PASSWORD
}
