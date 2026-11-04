package hk.pawfect.auth.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * The module's secret key material. One master secret ({@code pawfect.auth.jwt.secret}) is configured; separate
 * keys for signing JWTs, hashing one-time codes and signing the OAuth2 state cookie are derived from it, so a
 * leak of one derived value never exposes another.
 */
@Component
public class AuthKeys {

    private static final Logger log = LoggerFactory.getLogger(AuthKeys.class);
    private static final int MIN_SECRET_BYTES = 32;
    private static final String HMAC = "HmacSHA256";

    private final SecretKey jwtSigningKey;
    private final SecretKey otpHashingKey;
    private final SecretKey cookieSigningKey;

    public AuthKeys(AuthProperties properties) {
        byte[] master = masterSecret(properties.jwt().secret());
        this.jwtSigningKey = new SecretKeySpec(derive(master, "pawfect/jwt/v1"), HMAC);
        this.otpHashingKey = new SecretKeySpec(derive(master, "pawfect/otp/v1"), HMAC);
        this.cookieSigningKey = new SecretKeySpec(derive(master, "pawfect/oauth2-cookie/v1"), HMAC);
    }

    public SecretKey jwtSigningKey() {
        return jwtSigningKey;
    }

    public SecretKey otpHashingKey() {
        return otpHashingKey;
    }

    public SecretKey cookieSigningKey() {
        return cookieSigningKey;
    }

    /** HMAC-SHA256 of {@code data} under {@code key}. */
    public static byte[] hmac(SecretKey key, byte[] data) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(key);
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is unavailable", e);
        }
    }

    private static byte[] masterSecret(String configured) {
        if (configured == null || configured.isBlank()) {
            log.warn("pawfect.auth.jwt.secret (JWT_SECRET) is not set: using a random key for this process only. "
                    + "Tokens stop working on restart and are not shared between instances. Set it in every real environment.");
            byte[] random = new byte[MIN_SECRET_BYTES];
            new SecureRandom().nextBytes(random);
            return random;
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(configured.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("pawfect.auth.jwt.secret must be Base64, e.g. the output of `openssl rand -base64 48`", e);
        }
        if (decoded.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("pawfect.auth.jwt.secret must decode to at least " + MIN_SECRET_BYTES
                    + " bytes; got " + decoded.length + ". Generate one with `openssl rand -base64 48`.");
        }
        return decoded;
    }

    private static byte[] derive(byte[] master, String purpose) {
        return hmac(new SecretKeySpec(master, HMAC), purpose.getBytes(StandardCharsets.UTF_8));
    }
}
