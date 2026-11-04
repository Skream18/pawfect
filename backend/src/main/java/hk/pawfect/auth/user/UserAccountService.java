package hk.pawfect.auth.user;

import hk.pawfect.auth.AuthException;
import hk.pawfect.auth.AuthTime;
import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.shared.Role;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Creates accounts and signs people in: email + password (stored as a BCrypt hash), or Google.
 * Admin accounts are never created here (report §2.4.1).
 */
@Service
public class UserAccountService {

    /** Roles a person may pick at sign-up. Admins are created by Pawfect. */
    public static final Set<Role> SELF_SERVICE_ROLES = Set.of(Role.OWNER, Role.SITTER);
    private static final int MAX_NAME_LENGTH = 120;

    private final UserAccountRepository users;
    private final AuthTime time;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final AuthProperties.Password passwordSettings;
    /** Checked against when there's no real hash, so a missing account takes as long as a wrong password. */
    private final String timingDummyHash;

    public UserAccountService(UserAccountRepository users, AuthTime time, PasswordEncoder passwordEncoder,
                              PasswordPolicy passwordPolicy, AuthProperties properties) {
        this.users = users;
        this.time = time;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.passwordSettings = properties.password();
        this.timingDummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public Optional<UserAccount> findByEmail(String normalizedEmail) {
        return users.findByEmail(normalizedEmail);
    }

    @Transactional(readOnly = true)
    public Optional<UserAccount> findById(String id) {
        return users.findById(id);
    }

    /** Every account, for administration (the report's user list). */
    @Transactional(readOnly = true)
    public List<UserAccount> findAll() {
        return users.findAll();
    }

    /**
     * Disables an account (report 4.3.2, issueSanction). A disabled account can no longer sign in or use its token;
     * for an administrator acting on a user report or a failed verification.
     */
    @Transactional
    public UserAccount disable(String userId) {
        UserAccount account = users.findById(userId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "There's no account with this id."));
        account.disable();
        return account;
    }

    /** Fails with EMAIL_TAKEN or EMAIL_TAKEN_OTHER_ROLE if the email already has an account. */
    public void assertEmailFree(String normalizedEmail, Role wantedRole) {
        users.findByEmail(normalizedEmail).ifPresent(existing -> {
            throw emailTaken(existing, wantedRole);
        });
    }

    /**
     * Creates an account at the end of sign-up: the email was proven with a one-time code (the registration ticket),
     * and the person has now chosen their name and password.
     */
    @Transactional
    public UserAccount registerWithPassword(String normalizedEmail, Role role, String requestedName, String rawPassword) {
        requireSelfServiceRole(role);
        if (requestedName == null || requestedName.isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "NAME_REQUIRED", "Enter your name.");
        }
        passwordPolicy.check(rawPassword);
        assertEmailFree(normalizedEmail, role);
        Instant now = time.now();
        UserAccount account = new UserAccount(newUserId(), normalizedEmail, cleanName(requestedName, normalizedEmail),
                role, true, now);
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.recordSuccessfulLogin(now);
        return saveNew(account);
    }

    /**
     * Logs in with email and password. Unknown email, wrong password and Google-only accounts all get the same
     * BAD_CREDENTIALS answer (and take about the same time), so the form doesn't reveal who has an account. After
     * {@code maxFailedAttempts} wrong passwords in a row, password login is locked for {@code lockDuration}.
     * Wrong attempts are committed even though an error is returned, so the limit can't be dodged.
     */
    @Transactional(noRollbackFor = AuthException.class)
    public UserAccount authenticateWithPassword(String rawEmail, String rawPassword) {
        String email = EmailAddresses.normalize(rawEmail);
        String password = rawPassword == null ? "" : rawPassword;
        Optional<UserAccount> found = users.findByEmail(email);
        if (found.isEmpty()) {
            passwordEncoder.matches(password, timingDummyHash);
            throw badCredentials();
        }
        UserAccount account = found.get();
        Instant now = time.now();
        if (account.isLockedAt(now)) {
            throw new AuthException(HttpStatus.TOO_MANY_REQUESTS, "ACCOUNT_LOCKED",
                    "Too many wrong passwords. Try again in a few minutes.",
                    Duration.between(now, account.getLockedUntil()), Map.of("lockedUntil", account.getLockedUntil().toString()));
        }
        if (!account.hasPassword()) {
            passwordEncoder.matches(password, timingDummyHash);
            throw badCredentials();
        }
        if (!passwordEncoder.matches(password, account.getPasswordHash())) {
            account.recordFailedLogin(passwordSettings.maxFailedAttempts(), now.plus(passwordSettings.lockDuration()));
            throw badCredentials();
        }
        requireEnabled(account);
        account.recordSuccessfulLogin(now);
        return account;
    }

    /**
     * "Forgot password?": the email was just proven with a one-time code, so set the new password and sign in.
     * Also clears any lock from wrong passwords, and works for Google-only accounts (they gain a password).
     */
    @Transactional
    public UserAccount resetPassword(String normalizedEmail, String rawPassword) {
        passwordPolicy.check(rawPassword);
        UserAccount account = users.findByEmail(normalizedEmail)
                .orElseThrow(() -> new AuthException(HttpStatus.BAD_REQUEST, "BAD_TICKET",
                        "This reset link has expired. Start again with your email."));
        requireEnabled(account);
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.markEmailVerified();
        account.recordSuccessfulLogin(time.now());
        return account;
    }

    /** Checks name and password before a ticket is used up, so a typo doesn't cost the person their code. */
    public void checkRegistrationDetails(String requestedName, String rawPassword) {
        if (requestedName == null || requestedName.isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "NAME_REQUIRED", "Enter your name.");
        }
        passwordPolicy.check(rawPassword);
    }

    /** Checks a new password before a reset ticket is used up. */
    public void checkNewPassword(String rawPassword) {
        passwordPolicy.check(rawPassword);
    }

    /**
     * Finds or creates the account for a Google sign-in. An existing account keeps its role whatever was asked for;
     * a new one needs {@code requestedRole}. Google must vouch for the email before it is linked to an account.
     */
    @Transactional
    public UserAccount resolveGoogleUser(String googleSubject, String rawEmail, boolean emailVerifiedByGoogle,
                                         String googleName, Role requestedRole) {
        if (googleSubject == null || googleSubject.isBlank()) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "GOOGLE_LOGIN_FAILED", "Google didn't identify the account.");
        }
        Instant now = time.now();
        Optional<UserAccount> bySubject = users.findByGoogleSubject(googleSubject);
        if (bySubject.isPresent()) {
            UserAccount account = requireEnabled(bySubject.get());
            account.recordLogin(now);
            return account;
        }

        if (!emailVerifiedByGoogle) {
            throw new AuthException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED",
                    "Verify your email address with Google first, or sign up with your email and a password.");
        }
        String email = EmailAddresses.normalize(rawEmail);
        Optional<UserAccount> byEmail = users.findByEmail(email);
        if (byEmail.isPresent()) {
            UserAccount account = requireEnabled(byEmail.get());
            if (account.getGoogleSubject() != null && !account.getGoogleSubject().equals(googleSubject)) {
                throw new AuthException(HttpStatus.CONFLICT, "GOOGLE_ACCOUNT_MISMATCH",
                        "This email is already linked to a different Google account.");
            }
            account.linkGoogle(googleSubject);
            account.markEmailVerified();
            account.recordLogin(now);
            return account;
        }

        if (requestedRole == null) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "ROLE_REQUIRED",
                    "Choose whether you're a pet owner or a pet sitter to create your account.");
        }
        requireSelfServiceRole(requestedRole);
        UserAccount account = new UserAccount(newUserId(), email, cleanName(googleName, email), requestedRole, true, now);
        account.linkGoogle(googleSubject);
        account.recordLogin(now);
        return saveNew(account);
    }

    /** Changes the name shown on the account (the sign-up screen asks for it after the code step). */
    @Transactional
    public UserAccount rename(String userId, String requestedName) {
        UserAccount account = users.findById(userId)
                .orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "This account no longer exists. Sign in again."));
        requireEnabled(account);
        if (requestedName == null || requestedName.isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "NAME_REQUIRED", "Enter your name.");
        }
        account.rename(cleanName(requestedName, account.getEmail()));
        return account;
    }

    public UserAccount requireEnabled(UserAccount account) {
        if (!account.isEnabled()) {
            throw new AuthException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "This account has been disabled. Contact Pawfect support.");
        }
        return account;
    }

    public static void requireSelfServiceRole(Role role) {
        if (role == null || !SELF_SERVICE_ROLES.contains(role)) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "ROLE_NOT_ALLOWED", "Sign up as a pet owner (OWNER) or a pet sitter (SITTER).");
        }
    }

    private UserAccount saveNew(UserAccount account) {
        try {
            return users.saveAndFlush(account);
        } catch (DataIntegrityViolationException raced) {
            // Two sign-ups for the same email (or Google account) at once: the unique constraint decides. The session
            // is unusable after a failed flush, so answer without querying again; the transaction rolls back.
            throw new AuthException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "An account with this email already exists. Log in instead.");
        }
    }

    private static AuthException badCredentials() {
        return new AuthException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Email or password is incorrect.");
    }

    private static AuthException emailTaken(UserAccount existing, Role wantedRole) {
        if (existing.getRole() == wantedRole) {
            return new AuthException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "An account with this email already exists. Log in instead.");
        }
        return new AuthException(HttpStatus.CONFLICT, "EMAIL_TAKEN_OTHER_ROLE",
                "This email is already registered with a different account type. Use another email.");
    }

    private static String cleanName(String requested, String email) {
        String name = requested == null ? "" : requested.strip().replaceAll("\\s+", " ");
        if (name.isEmpty()) name = EmailAddresses.nameFrom(email);
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
    }

    private static String newUserId() {
        return "usr_" + UUID.randomUUID().toString().replace("-", "");
    }
}
