package hk.pawfect.auth.user;

import hk.pawfect.shared.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;

/**
 * A person who can sign in. The role is chosen once at sign-up and never changes (report §2.4.1); one email
 * belongs to exactly one account and so to one role.
 */
@Entity
@Table(name = "auth_user_accounts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_auth_user_accounts_email", columnNames = "email"),
                @UniqueConstraint(name = "uk_auth_user_accounts_google_subject", columnNames = "google_subject")
        },
        indexes = @Index(name = "ix_auth_user_accounts_role", columnList = "role"))
public class UserAccount {

    @Id
    @Column(length = 64)
    private String id;

    /** Always lower-case and trimmed (see {@link EmailAddresses#normalize}). */
    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, updatable = false)
    private Role role;

    /** Google's stable account id ({@code sub}), once the person has signed in with Google. */
    @Column(name = "google_subject", length = 255)
    private String googleSubject;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    /** BCrypt hash of the password. Null for accounts that only sign in with Google. */
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    /** Wrong passwords in a row since the last successful login (null means none). */
    @Column(name = "failed_login_attempts")
    private Integer failedLoginAttempts;

    /** Password login is refused until this moment after too many wrong passwords. */
    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Version
    private Long version;

    protected UserAccount() {
    }

    public UserAccount(String id, String email, String displayName, Role role, boolean emailVerified, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.email = Objects.requireNonNull(email, "email");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.role = Objects.requireNonNull(role, "role");
        this.emailVerified = emailVerified;
        this.enabled = true;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public void recordLogin(Instant at) {
        this.lastLoginAt = at;
    }

    public void markEmailVerified() {
        this.emailVerified = true;
    }

    public void linkGoogle(String subject) {
        this.googleSubject = Objects.requireNonNull(subject, "subject");
    }

    public void disable() {
        this.enabled = false;
    }

    public void rename(String displayName) {
        this.displayName = Objects.requireNonNull(displayName, "displayName");
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    public boolean isLockedAt(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** Counts a wrong password; once {@code maxAttempts} is reached, locks password login until {@code lockUntil}. */
    public void recordFailedLogin(int maxAttempts, Instant lockUntil) {
        int failures = (failedLoginAttempts == null ? 0 : failedLoginAttempts) + 1;
        if (failures >= maxAttempts) {
            this.lockedUntil = lockUntil;
            this.failedLoginAttempts = 0;
        } else {
            this.failedLoginAttempts = failures;
        }
    }

    public void recordSuccessfulLogin(Instant at) {
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
        this.lastLoginAt = at;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public String getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Role getRole() {
        return role;
    }

    public String getGoogleSubject() {
        return googleSubject;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }
}
