package hk.pawfect.auth;

import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * A sign-in or sign-up failure with a stable {@link #code()} the frontend can branch on (the same codes the
 * frontend's AuthApi documents: INVALID_EMAIL, EMAIL_TAKEN, BAD_CODE, CODE_EXPIRED, TOO_MANY_TRIES, ...).
 */
public class AuthException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Duration retryAfter;
    private final Map<String, Object> details;

    public AuthException(HttpStatus status, String code, String message) {
        this(status, code, message, null, Map.of());
    }

    public AuthException(HttpStatus status, String code, String message, Duration retryAfter, Map<String, Object> details) {
        super(message);
        this.status = Objects.requireNonNull(status, "status");
        this.code = Objects.requireNonNull(code, "code");
        this.retryAfter = retryAfter;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }

    /** When set, the client may try again after this long (sent as a Retry-After header). */
    public Duration retryAfter() {
        return retryAfter;
    }

    /** Extra machine-readable fields added to the problem response, e.g. attemptsRemaining. */
    public Map<String, Object> details() {
        return details;
    }
}
