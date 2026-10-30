package hk.pawfect.auth;

import hk.pawfect.auth.config.AuthProperties;

import java.time.Duration;
import java.util.Base64;
import java.util.List;

/**
 * Builds {@link AuthProperties} with the module's default values, for unit tests that run without Spring.
 * Public so the unit tests in the sub-packages (mail, oauth2, config, web, otp) can use it too.
 */
public final class AuthTestProperties {

    /** A fixed, valid 48-byte master secret (Base64). */
    public static final String SECRET = Base64.getEncoder().encodeToString(new byte[48]);

    /** Where the browser is sent back to after Google sign-in. */
    public static final String CALLBACK_URL = "http://localhost:5173/auth/callback";

    private AuthTestProperties() {
    }

    public static AuthProperties defaults() {
        return builder().build();
    }

    public static AuthProperties withSecret(String secret) {
        return builder().secret(secret).build();
    }

    public static AuthProperties withOtpLength(int length) {
        return builder().otpLength(length).build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Defaults match application.yml, except BCrypt strength 10 (the fastest allowed) to keep tests quick. */
    public static final class Builder {

        private String secret = SECRET;
        private int otpLength = 6;
        private int bcryptStrength = 10;
        private AuthProperties.Mail mail = new AuthProperties.Mail("log", "", "no-reply@pawfect.hk", "Pawfect", "", false);
        private String googleClientId = "";
        private String googleClientSecret = "";
        private String callbackUrl = CALLBACK_URL;

        private Builder() {
        }

        public Builder secret(String secret) {
            this.secret = secret;
            return this;
        }

        public Builder otpLength(int otpLength) {
            this.otpLength = otpLength;
            return this;
        }

        public Builder bcryptStrength(int bcryptStrength) {
            this.bcryptStrength = bcryptStrength;
            return this;
        }

        public Builder mail(AuthProperties.Mail mail) {
            this.mail = mail;
            return this;
        }

        public Builder google(String clientId, String clientSecret) {
            this.googleClientId = clientId;
            this.googleClientSecret = clientSecret;
            return this;
        }

        public Builder callbackUrl(String callbackUrl) {
            this.callbackUrl = callbackUrl;
            return this;
        }

        public AuthProperties build() {
            return new AuthProperties(false,
                    new AuthProperties.Jwt(secret, "pawfect", "pawfect-app", Duration.ofHours(1)),
                    new AuthProperties.Otp(otpLength, Duration.ofMinutes(10), 5, Duration.ofSeconds(30), 5, Duration.ofHours(24)),
                    new AuthProperties.Password(8, bcryptStrength, 5, Duration.ofMinutes(15), Duration.ofMinutes(30)),
                    mail,
                    new AuthProperties.Google(googleClientId, googleClientSecret,
                            "{baseUrl}/api/auth/oauth2/callback/{registrationId}", Duration.ofMinutes(5), true),
                    new AuthProperties.Frontend(callbackUrl, List.of("http://localhost:5173")));
        }
    }
}
