package hk.pawfect.auth.otp;

import hk.pawfect.shared.Role;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Converter;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;

/**
 * One emailed code, and the ticket it turns into once verified. Only keyed hashes of the code and the ticket are
 * stored, so a database leak reveals neither. A registration challenge also remembers the role chosen.
 *
 * <p>{@code purpose} and {@code status} are stored as plain text (through converters rather than
 * {@code @Enumerated}), so adding a value later never trips a database check constraint.
 */
@Entity
@Table(name = "auth_otp_challenges", indexes = {
        @Index(name = "ix_auth_otp_email_purpose_status", columnList = "email, purpose, status"),
        @Index(name = "ix_auth_otp_created_at", columnList = "created_at"),
        @Index(name = "ix_auth_otp_ticket_hash", columnList = "ticket_hash")
})
public class OtpChallenge {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 254)
    private String email;

    @Convert(converter = PurposeConverter.class)
    @Column(nullable = false, length = 32)
    private OtpPurpose purpose;

    @Convert(converter = StatusConverter.class)
    @Column(nullable = false, length = 32)
    private OtpStatus status;

    /** Base64 HMAC-SHA256 of the code, bound to this challenge's id, email and purpose. */
    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    /** For REGISTER: the role the account will get. */
    @Enumerated(EnumType.STRING)
    @Column(name = "requested_role", length = 16)
    private Role requestedRole;

    /** Not used any more (the name is now given with the password); kept so older rows still load. */
    @Column(name = "requested_name", length = 120)
    private String requestedName;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "resend_available_at", nullable = false)
    private Instant resendAvailableAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    /** Base64 HMAC-SHA256 of the ticket handed out after the right code; null until then. */
    @Column(name = "ticket_hash", length = 64)
    private String ticketHash;

    @Column(name = "ticket_expires_at")
    private Instant ticketExpiresAt;

    @Version
    private Long version;

    protected OtpChallenge() {
    }

    public OtpChallenge(String id, String email, OtpPurpose purpose, String codeHash, Role requestedRole,
                        Instant createdAt, Instant expiresAt, Instant resendAvailableAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.email = Objects.requireNonNull(email, "email");
        this.purpose = Objects.requireNonNull(purpose, "purpose");
        this.codeHash = Objects.requireNonNull(codeHash, "codeHash");
        this.requestedRole = requestedRole;
        this.status = OtpStatus.ACTIVE;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        this.resendAvailableAt = Objects.requireNonNull(resendAvailableAt, "resendAvailableAt");
    }

    public boolean isExpiredAt(Instant now) {
        return !now.isBefore(expiresAt);
    }

    /** Counts a wrong guess and returns how many have been made. */
    public int recordFailedAttempt() {
        return ++attempts;
    }

    public void close(OtpStatus outcome, Instant at) {
        if (outcome == OtpStatus.ACTIVE || outcome == OtpStatus.VERIFIED) {
            throw new IllegalArgumentException("close needs a final status");
        }
        this.status = outcome;
        this.closedAt = at;
    }

    /** The right code was entered: from now on only the ticket can be used, once, before it expires. */
    public void verified(String ticketHash, Instant ticketExpiresAt) {
        if (status != OtpStatus.ACTIVE) throw new IllegalStateException("Only an active code can be verified");
        this.status = OtpStatus.VERIFIED;
        this.ticketHash = Objects.requireNonNull(ticketHash, "ticketHash");
        this.ticketExpiresAt = Objects.requireNonNull(ticketExpiresAt, "ticketExpiresAt");
    }

    public boolean isTicketExpiredAt(Instant now) {
        return ticketExpiresAt == null || !now.isBefore(ticketExpiresAt);
    }

    public String getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public OtpPurpose getPurpose() {
        return purpose;
    }

    public OtpStatus getStatus() {
        return status;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public Role getRequestedRole() {
        return requestedRole;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getResendAvailableAt() {
        return resendAvailableAt;
    }

    public Instant getTicketExpiresAt() {
        return ticketExpiresAt;
    }

    @Converter
    public static class PurposeConverter implements AttributeConverter<OtpPurpose, String> {
        @Override
        public String convertToDatabaseColumn(OtpPurpose value) {
            return value == null ? null : value.name();
        }

        @Override
        public OtpPurpose convertToEntityAttribute(String value) {
            return value == null ? null : OtpPurpose.valueOf(value);
        }
    }

    @Converter
    public static class StatusConverter implements AttributeConverter<OtpStatus, String> {
        @Override
        public String convertToDatabaseColumn(OtpStatus value) {
            return value == null ? null : value.name();
        }

        @Override
        public OtpStatus convertToEntityAttribute(String value) {
            return value == null ? null : OtpStatus.valueOf(value);
        }
    }
}
