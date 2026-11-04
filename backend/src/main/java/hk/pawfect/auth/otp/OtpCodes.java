package hk.pawfect.auth.otp;

import hk.pawfect.auth.config.AuthKeys;
import hk.pawfect.auth.config.AuthProperties;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Generates numeric one-time codes and checks them against their stored hash in constant time. */
@Component
public class OtpCodes {

    private final SecureRandom random = new SecureRandom();
    private final AuthKeys keys;
    private final int length;

    public OtpCodes(AuthKeys keys, AuthProperties properties) {
        this.keys = keys;
        this.length = properties.otp().length();
        if (length < 4 || length > 10) {
            throw new IllegalStateException("pawfect.auth.otp.length must be between 4 and 10; got " + length);
        }
    }

    public int length() {
        return length;
    }

    /** A uniformly random code of {@link #length()} digits, leading zeros included. */
    public String generate() {
        StringBuilder code = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            code.append((char) ('0' + random.nextInt(10)));
        }
        return code.toString();
    }

    public String hash(String challengeId, String email, OtpPurpose purpose, String code) {
        String material = challengeId + '\n' + email + '\n' + purpose.name() + '\n' + code;
        return Base64.getEncoder().encodeToString(AuthKeys.hmac(keys.otpHashingKey(), material.getBytes(StandardCharsets.UTF_8)));
    }

    /** A random, single-use ticket (256 bits) handed out once the right code is entered. */
    public String newTicket() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Only this hash of a ticket is stored, so the database alone can't be used to finish someone's sign-up. */
    public String hashTicket(String ticket) {
        String material = "ticket\n" + ticket;
        return Base64.getEncoder().encodeToString(AuthKeys.hmac(keys.otpHashingKey(), material.getBytes(StandardCharsets.UTF_8)));
    }

    public boolean matches(OtpChallenge challenge, String submittedCode) {
        if (submittedCode == null || submittedCode.length() != length || !submittedCode.chars().allMatch(Character::isDigit)) {
            return false;
        }
        byte[] expected = challenge.getCodeHash().getBytes(StandardCharsets.US_ASCII);
        byte[] actual = hash(challenge.getId(), challenge.getEmail(), challenge.getPurpose(), submittedCode)
                .getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, actual);
    }
}
