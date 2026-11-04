package hk.pawfect.account;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;

/** Reset Password: email a 6-digit code, then set a new password. The same reply is used when the email is unknown. */
@Service
public class PasswordResetService {

    public static final String REQUESTED = "If that email is registered, we sent a code.";
    public static final String UPDATED = "Password updated. You can log in with the new password.";
    public static final String INVALID_CODE = "invalid code try again";
    public static final String EXPIRED = "This code has expired. Request a new one.";
    public static final String TOO_MANY_TRIES = "Too many tries. Request a new one.";
    public static final String WEAK_PASSWORD = "Use at least 8 characters.";
    public static final String INVALID_EMAIL = "Enter a valid email address.";

    static final Duration CODE_TTL = Duration.ofMinutes(10);
    static final Duration RESEND_AFTER = Duration.ofSeconds(30);
    static final int MAX_TRIES = 5;
    static final int MIN_PASSWORD = 8;

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final AccountRepository accounts;
    private final PasswordResetCodeRepository codes;
    private final MailSender mail;
    private final PasswordEncoder passwords;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(AccountRepository accounts, PasswordResetCodeRepository codes, MailSender mail,
                                PasswordEncoder passwords) {
        this.accounts = accounts;
        this.codes = codes;
        this.mail = mail;
        this.passwords = passwords;
    }

    @Transactional
    public String request(String email, Instant now) {
        String normalized = requireEmail(email);
        Optional<Account> account = accounts.findByEmail(normalized).filter(Account::activated);
        if (account.isEmpty()) return REQUESTED;

        Optional<PasswordResetCode> active = codes.findActive(account.get().id());
        if (active.isPresent() && now.isBefore(active.get().sentAt().plus(RESEND_AFTER))) {
            return REQUESTED;
        }

        codes.invalidateActive(account.get().id());
        String code = sixDigits();
        codes.save(PasswordResetCode.issue(account.get().id(), passwords.encode(code), now, now.plus(CODE_TTL)));
        mail.send(normalized, "Reset your Pawfect password",
                "Your Pawfect password reset code is " + code + ". It expires in 10 minutes.");
        return REQUESTED;
    }

    @Transactional
    public void confirm(String email, String code, String newPassword, Instant now) {
        if (newPassword == null || newPassword.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException(WEAK_PASSWORD);
        }
        Account account = accounts.findByEmail(requireEmail(email))
                .orElseThrow(() -> new IllegalArgumentException(INVALID_CODE));
        PasswordResetCode reset = codes.findActive(account.id())
                .orElseThrow(() -> new IllegalArgumentException(INVALID_CODE));
        if (now.isAfter(reset.expiresAt())) throw new IllegalArgumentException(EXPIRED);
        if (reset.tries() >= MAX_TRIES) throw new IllegalArgumentException(TOO_MANY_TRIES);
        if (code == null || !passwords.matches(code.trim(), reset.codeHash())) {
            reset.recordFailure();
            codes.save(reset);
            throw new IllegalArgumentException(INVALID_CODE);
        }
        account.changePassword(passwords.encode(newPassword));
        reset.consume();
        accounts.save(account);
        codes.save(reset);
    }

    private static String requireEmail(String email) {
        if (email == null || !EMAIL.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException(INVALID_EMAIL);
        }
        return Account.normalizeEmail(email);
    }

    private String sixDigits() {
        return "%06d".formatted(random.nextInt(1_000_000));
    }
}
