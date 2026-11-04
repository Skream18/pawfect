package hk.pawfect.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

/**
 * Settings for the authentication module, bound from {@code pawfect.auth.*}. Every value has a default, so the
 * application starts without any of them (codes are then written to the log instead of emailed, the JWT key is
 * generated per process, and Google sign-in is switched off).
 */
@ConfigurationProperties("pawfect.auth")
public record AuthProperties(
        /*
         * false (default): every existing endpoint keeps working with the dev X-Pawfect-Actor header; a valid
         * Bearer token, when sent, overrides that header. true: /api/** requires a Bearer token and any
         * client-supplied X-Pawfect-Actor header is ignored.
         */
        @DefaultValue("false") boolean enforceJwt,
        @DefaultValue Jwt jwt,
        @DefaultValue Otp otp,
        @DefaultValue Password password,
        @DefaultValue Mail mail,
        @DefaultValue Google google,
        @DefaultValue Frontend frontend) {

    public record Password(
            @DefaultValue("8") int minLength,
            /* BCrypt work factor: each +1 doubles the time to check a password (12 is about 0.25 s). */
            @DefaultValue("12") int bcryptStrength,
            /* Wrong passwords in a row before the account is locked for lockDuration. */
            @DefaultValue("5") int maxFailedAttempts,
            @DefaultValue("15m") Duration lockDuration,
            /*
             * After the right code is entered (sign-up or "Forgot password?"), how long the person has to choose
             * their password. The ticket works once.
             */
            @DefaultValue("30m") Duration ticketTtl) {
    }

    public record Jwt(
            /* Base64-encoded HMAC key of at least 32 bytes. Blank: a random key per process (dev only). */
            @DefaultValue("") String secret,
            @DefaultValue("pawfect") String issuer,
            @DefaultValue("pawfect-app") String audience,
            @DefaultValue("60m") Duration accessTokenTtl) {
    }

    public record Otp(
            @DefaultValue("6") int length,
            @DefaultValue("10m") Duration ttl,
            @DefaultValue("5") int maxAttempts,
            @DefaultValue("30s") Duration resendCooldown,
            @DefaultValue("5") int maxCodesPerHour,
            /* How long used and expired codes are kept before the cleanup job deletes them. */
            @DefaultValue("24h") Duration retention) {
    }

    public record Mail(
            /* "sendgrid" in every real environment; "log" writes codes to the application log (dev only). */
            @DefaultValue("log") String provider,
            @DefaultValue("") String sendgridApiKey,
            @DefaultValue("no-reply@pawfect.hk") String fromAddress,
            @DefaultValue("Pawfect") String fromName,
            /* Optional SendGrid dynamic template id; it receives {{code}}, {{minutes}} and {{purpose}}. */
            @DefaultValue("") String sendgridTemplateId,
            /* SendGrid validates the request but delivers nothing. For staging smoke tests. */
            @DefaultValue("false") boolean sandboxMode) {
    }

    public record Google(
            @DefaultValue("") String clientId,
            @DefaultValue("") String clientSecret,
            @DefaultValue("{baseUrl}/api/auth/oauth2/callback/{registrationId}") String redirectUri,
            /* How long a user has to finish the Google consent screen. */
            @DefaultValue("5m") Duration stateCookieTtl,
            /* Set false only for plain-http local development. */
            @DefaultValue("true") boolean cookieSecure) {

        public boolean enabled() {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }
    }

    public record Frontend(
            /* Where the browser lands after Google sign-in; the token arrives in the URL fragment. */
            @DefaultValue("http://localhost:5173/auth/callback") String oauth2CallbackUrl,
            /* Origins allowed to call the API from a browser (CORS). The Vite dev proxy needs none. */
            @DefaultValue("http://localhost:5173") List<String> allowedOrigins) {
    }
}
