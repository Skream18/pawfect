package hk.pawfect.auth.user;

import hk.pawfect.auth.AuthException;
import hk.pawfect.auth.config.AuthProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * What counts as an acceptable password. The minimum matches the sign-up screen (MIN_PASSWORD = 8). The maximum is
 * BCrypt's: it only reads the first 72 bytes, so longer passwords are refused rather than silently cut short.
 */
@Component
public class PasswordPolicy {

    private static final int MAX_BYTES = 72;

    private final int minLength;

    public PasswordPolicy(AuthProperties properties) {
        this.minLength = properties.password().minLength();
    }

    public void check(String password) {
        if (password == null || password.length() < minLength) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "Use at least " + minLength + " characters.");
        }
        if (password.isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "A password can't be only spaces.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "That password is too long. Use at most 72 characters.");
        }
    }
}
