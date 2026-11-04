package hk.pawfect.auth.mail;

import hk.pawfect.auth.otp.OtpPurpose;

import java.time.Duration;

/** A one-time code to deliver to {@code to}. */
public record OtpEmail(String to, String code, OtpPurpose purpose, Duration validFor) {

    public long validForMinutes() {
        return Math.max(1, validFor.toMinutes());
    }
}
