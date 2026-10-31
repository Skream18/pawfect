package hk.pawfect.auth.otp;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import hk.pawfect.auth.AuthException;
import hk.pawfect.auth.AuthTime;
import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.auth.mail.EmailSender;
import hk.pawfect.auth.mail.OtpEmail;
import hk.pawfect.auth.user.EmailAddresses;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountService;
import hk.pawfect.shared.Role;

/**
 * Emailed one-time codes, used to prove an email address before choosing a password, for sign-up (REGISTER) and
 * for "Forgot password?" (RESET_PASSWORD):
 * <ol>
 *   <li>{@link #requestCode}: checks the request, stores a hashed code and emails it through {@link EmailSender};</li>
 *   <li>{@link #verifyCode}: checks the code (limited tries, limited lifetime) and hands out a single-use ticket;</li>
 *   <li>{@link #redeemTicket}: used once, when the person submits their password (and name, for sign-up).</li>
 * </ol>
 * Limits: one live code per email and purpose, a cooldown before a new code, and a cap on codes per hour.
 */
@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final Duration HOUR = Duration.ofHours(1);

    private final OtpChallengeRepository challenges;
    private final OtpCodes codes;
    private final EmailSender emailSender;
    private final UserAccountService users;
    private final AuthProperties.Otp settings;
    private final Duration ticketTtl;
    private final AuthTime time;
    private final TransactionTemplate transactions;

    public OtpService(OtpChallengeRepository challenges, OtpCodes codes, EmailSender emailSender,
                      UserAccountService users, AuthProperties properties, AuthTime time,
                      PlatformTransactionManager transactionManager) {
        this.challenges = challenges;
        this.codes = codes;
        this.emailSender = emailSender;
        this.users = users;
        this.settings = properties.otp();
        this.ticketTtl = properties.password().ticketTtl();
        this.time = time;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    /**
     * Emails a code. REGISTER: an address that already has an account is refused with EMAIL_TAKEN /
     * EMAIL_TAKEN_OTHER_ROLE, as the sign-up screen needs to say so. RESET_PASSWORD: an address without an active
     * account gets the same answer but no email, so the form can't be used to discover who has an account.
     */
    @Transactional
    public CodeSent requestCode(String rawEmail, OtpPurpose purpose, Role role) {
        String email = EmailAddresses.normalize(rawEmail);
        Instant now = time.now();

        if (purpose == OtpPurpose.REGISTER) {
            UserAccountService.requireSelfServiceRole(role);
            users.assertEmailFree(email, role);
        } else {
            Optional<UserAccount> account = users.findByEmail(email);
            if (account.isEmpty() || !account.get().isEnabled()) {
                log.info("Password reset requested for an address without an active account; no email sent");
                return new CodeSent(email, now.plus(settings.ttl()), now.plus(settings.resendCooldown()));
            }
        }

        Optional<OtpChallenge> live = challenges.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(email, purpose, OtpStatus.ACTIVE);
        if (live.isPresent() && now.isBefore(live.get().getResendAvailableAt())) {
            Duration wait = Duration.between(now, live.get().getResendAvailableAt());
            throw new AuthException(HttpStatus.TOO_MANY_REQUESTS, "RESEND_TOO_SOON",
                    "Wait a few seconds before asking for another code.", roundUp(wait),
                    Map.of("resendAt", live.get().getResendAvailableAt().toString()));
        }
        if (challenges.countByEmailAndCreatedAtAfter(email, now.minus(HOUR)) >= settings.maxCodesPerHour()) {
            throw new AuthException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_CODES",
                    "Too many codes were requested for this email. Try again in an hour.", HOUR, Map.of());
        }

        for (OtpChallenge previous : challenges.findByEmailAndPurposeAndStatus(email, purpose, OtpStatus.ACTIVE)) {
            previous.close(OtpStatus.SUPERSEDED, now);
        }

        String id = UUID.randomUUID().toString();
        String code = codes.generate();
        OtpChallenge challenge = new OtpChallenge(id, email, purpose, codes.hash(id, email, purpose, code),
                purpose == OtpPurpose.REGISTER ? role : null,
                now, now.plus(settings.ttl()), now.plus(settings.resendCooldown()));
        challenges.save(challenge);

        // Sent inside the transaction: if the provider refuses, the code is rolled back and never becomes usable.
        emailSender.sendOtp(new OtpEmail(email, code, purpose, settings.ttl()));
        return new CodeSent(email, challenge.getExpiresAt(), challenge.getResendAvailableAt());
    }

    /**
     * Checks the code and returns a single-use ticket for the next step. A wrong guess is committed before the error
     * is returned, so the try limit can't be dodged; after {@code maxAttempts} wrong guesses the code stops working.
     */
    public Ticket verifyCode(String rawEmail, OtpPurpose purpose, String submittedCode) {
        String email = EmailAddresses.normalize(rawEmail);
        Checked checked = Objects.requireNonNull(transactions.execute(status -> check(email, purpose, submittedCode)));
        if (checked.failure() != null) throw checked.failure();
        return checked.ticket();
    }

    /**
     * Uses up a ticket from {@link #verifyCode}. Fails with BAD_TICKET if it's unknown, expired, already used, or
     * was issued for the other purpose.
     */
    @Transactional
    public RedeemedTicket redeemTicket(String ticket, OtpPurpose purpose) {
        if (ticket == null || ticket.isBlank()) throw badTicket(purpose);
        Instant now = time.now();
        OtpChallenge challenge = challenges.findByTicketHash(codes.hashTicket(ticket.trim()))
                .filter(c -> c.getStatus() == OtpStatus.VERIFIED && c.getPurpose() == purpose)
                .orElseThrow(() -> badTicket(purpose));
        if (challenge.isTicketExpiredAt(now)) {
            challenge.close(OtpStatus.EXPIRED, now);
            throw badTicket(purpose);
        }
        challenge.close(OtpStatus.COMPLETED, now);
        return new RedeemedTicket(challenge.getEmail(), challenge.getRequestedRole());
    }

    /** Runs in its own transaction; returns failures instead of throwing so a wrong guess still commits. */
    private Checked check(String email, OtpPurpose purpose, String submittedCode) {
        Instant now = time.now();
        Optional<OtpChallenge> found = challenges.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(email, purpose, OtpStatus.ACTIVE);
        if (found.isEmpty()) {
            return Checked.failed(new AuthException(HttpStatus.BAD_REQUEST, "NO_CODE",
                    "There's no active code for this email. Ask for a new one."));
        }
        OtpChallenge challenge = found.get();
        if (challenge.isExpiredAt(now)) {
            challenge.close(OtpStatus.EXPIRED, now);
            return Checked.failed(new AuthException(HttpStatus.BAD_REQUEST, "CODE_EXPIRED",
                    "This code has expired. Ask for a new one."));
        }
        if (!codes.matches(challenge, submittedCode)) {
            int attempts = challenge.recordFailedAttempt();
            int remaining = Math.max(0, settings.maxAttempts() - attempts);
            if (remaining == 0) {
                challenge.close(OtpStatus.LOCKED, now);
                return Checked.failed(new AuthException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_TRIES",
                        "Too many wrong codes. Ask for a new one.", null, Map.of("attemptsRemaining", 0)));
            }
            return Checked.failed(new AuthException(HttpStatus.BAD_REQUEST, "BAD_CODE",
                    "That code isn't right. Check the email and try again.", null, Map.of("attemptsRemaining", remaining)));
        }
        String ticket = codes.newTicket();
        Instant ticketExpiresAt = now.plus(ticketTtl);
        challenge.verified(codes.hashTicket(ticket), ticketExpiresAt);
        return new Checked(null, new Ticket(ticket, email, purpose, ticketExpiresAt));
    }

    /** Deletes codes older than the retention period. */
    @Transactional
    public int purgeOlderThan(Duration retention) {
        return challenges.deleteCreatedBefore(time.now().minus(retention));
    }

    private static AuthException badTicket(OtpPurpose purpose) {
        return new AuthException(HttpStatus.BAD_REQUEST, "BAD_TICKET", purpose == OtpPurpose.REGISTER
                ? "This sign-up has timed out. Start again with your email."
                : "This password reset has timed out. Start again with your email.");
    }

    private static Duration roundUp(Duration d) {
        long seconds = d.toSeconds() + (d.toMillisPart() > 0 ? 1 : 0);
        return Duration.ofSeconds(Math.max(1, seconds));
    }

    /** A code was emailed (or, for an unknown RESET_PASSWORD address, the same answer without an email). */
    public record CodeSent(String email, Instant expiresAt, Instant resendAt) {
    }

    /** Proof the right code was entered. The value is shown once and only its hash is stored. */
    public record Ticket(String value, String email, OtpPurpose purpose, Instant expiresAt) {
    }

    /** What a used ticket proved: the email, and for REGISTER the role chosen in step 1. */
    public record RedeemedTicket(String email, Role requestedRole) {
    }

    private record Checked(AuthException failure, Ticket ticket) {
        static Checked failed(AuthException failure) {
            return new Checked(failure, null);
        }
    }
}
