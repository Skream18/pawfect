package hk.pawfect.auth;

import hk.pawfect.auth.mail.EmailDeliveryException;
import hk.pawfect.auth.otp.OtpChallenge;
import hk.pawfect.auth.otp.OtpPurpose;
import hk.pawfect.auth.otp.OtpStatus;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The rules kept inside the stored objects themselves: codes, accounts and errors. No Spring, no database. */
class AuthModelRulesTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    // ---- One emailed code (OtpChallenge) ---------------------------------------------------------------------------

    @Test
    void aCodeExpiresExactlyAtItsExpiryTime() {
        OtpChallenge code = newCode();

        assertThat(code.isExpiredAt(NOW.plusSeconds(599))).isFalse();
        assertThat(code.isExpiredAt(NOW.plusSeconds(600))).isTrue();
    }

    @Test
    void aCodeCanOnlyBeClosedWithAFinalStatus() {
        OtpChallenge code = newCode();

        assertThatThrownBy(() -> code.close(OtpStatus.ACTIVE, NOW)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> code.close(OtpStatus.VERIFIED, NOW)).isInstanceOf(IllegalArgumentException.class);

        code.close(OtpStatus.SUPERSEDED, NOW);
        assertThat(code.getStatus()).isEqualTo(OtpStatus.SUPERSEDED);
    }

    @Test
    void onlyAnActiveCodeCanBeVerified() {
        OtpChallenge closed = newCode();
        closed.close(OtpStatus.LOCKED, NOW);

        assertThatThrownBy(() -> closed.verified("ticket-hash", NOW.plusSeconds(1800))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aTicketCountsAsExpiredUntilOneIsIssued() {
        OtpChallenge code = newCode();
        assertThat(code.isTicketExpiredAt(NOW)).isTrue();

        code.verified("ticket-hash", NOW.plusSeconds(1800));

        assertThat(code.getStatus()).isEqualTo(OtpStatus.VERIFIED);
        assertThat(code.isTicketExpiredAt(NOW.plusSeconds(1799))).isFalse();
        assertThat(code.isTicketExpiredAt(NOW.plusSeconds(1800))).isTrue();
    }

    @Test
    void wrongGuessesAreCounted() {
        OtpChallenge code = newCode();

        assertThat(code.recordFailedAttempt()).isEqualTo(1);
        assertThat(code.recordFailedAttempt()).isEqualTo(2);
        assertThat(code.getAttempts()).isEqualTo(2);
    }

    @Test
    void purposeAndStatusAreStoredAsPlainText() {
        OtpChallenge.PurposeConverter purposes = new OtpChallenge.PurposeConverter();
        OtpChallenge.StatusConverter statuses = new OtpChallenge.StatusConverter();

        assertThat(purposes.convertToDatabaseColumn(OtpPurpose.RESET_PASSWORD)).isEqualTo("RESET_PASSWORD");
        assertThat(purposes.convertToEntityAttribute("REGISTER")).isEqualTo(OtpPurpose.REGISTER);
        assertThat(purposes.convertToDatabaseColumn(null)).isNull();
        assertThat(purposes.convertToEntityAttribute(null)).isNull();
        assertThat(statuses.convertToDatabaseColumn(OtpStatus.COMPLETED)).isEqualTo("COMPLETED");
        assertThat(statuses.convertToEntityAttribute("LOCKED")).isEqualTo(OtpStatus.LOCKED);
        assertThat(statuses.convertToDatabaseColumn(null)).isNull();
        assertThat(statuses.convertToEntityAttribute(null)).isNull();
    }

    // ---- An account (UserAccount) ----------------------------------------------------------------------------------

    @Test
    void theFifthWrongPasswordLocksTheAccount() {
        UserAccount account = newAccount();
        Instant lockUntil = NOW.plus(Duration.ofMinutes(15));

        for (int i = 0; i < 4; i++) {
            account.recordFailedLogin(5, lockUntil);
        }
        assertThat(account.isLockedAt(NOW)).isFalse();

        account.recordFailedLogin(5, lockUntil);

        assertThat(account.isLockedAt(NOW)).isTrue();
        assertThat(account.isLockedAt(lockUntil)).isFalse();
        assertThat(account.getLockedUntil()).isEqualTo(lockUntil);
    }

    @Test
    void aSuccessfulLoginClearsTheLockAndTheCount() {
        UserAccount account = newAccount();
        for (int i = 0; i < 5; i++) {
            account.recordFailedLogin(5, NOW.plus(Duration.ofMinutes(15)));
        }

        account.recordSuccessfulLogin(NOW);

        assertThat(account.isLockedAt(NOW)).isFalse();
        assertThat(account.getLastLoginAt()).isEqualTo(NOW);
        for (int i = 0; i < 4; i++) {
            account.recordFailedLogin(5, NOW.plus(Duration.ofMinutes(15)));
        }
        assertThat(account.isLockedAt(NOW)).isFalse();
    }

    @Test
    void anAccountStartsWithoutPasswordAndEnabled() {
        UserAccount account = newAccount();

        assertThat(account.hasPassword()).isFalse();
        assertThat(account.isEnabled()).isTrue();
        assertThat(account.getCreatedAt()).isEqualTo(NOW);

        account.setPasswordHash("$2a$10$hash");
        account.disable();

        assertThat(account.hasPassword()).isTrue();
        assertThat(account.isEnabled()).isFalse();
    }

    // ---- Errors ----------------------------------------------------------------------------------------------------

    @Test
    void anErrorWithoutDetailsHasAnEmptyDetailMap() {
        AuthException e = new AuthException(HttpStatus.BAD_REQUEST, "BAD_TICKET", "Start again.", null, null);

        assertThat(e.details()).isEmpty();
        assertThat(e.retryAfter()).isNull();
        assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void anEmailErrorKeepsTheProviderReasonForTheLogsOnly() {
        IOException cause = new IOException("timeout");

        EmailDeliveryException e = new EmailDeliveryException("SendGrid unreachable: timeout", cause);

        assertThat(e.providerDetail()).isEqualTo("SendGrid unreachable: timeout");
        assertThat(e.getCause()).isSameAs(cause);
        assertThat(e.getMessage()).doesNotContain("SendGrid");
    }

    private static OtpChallenge newCode() {
        return new OtpChallenge("otp_1", "mei@example.com", OtpPurpose.REGISTER, "code-hash", Role.OWNER,
                NOW, NOW.plusSeconds(600), NOW.plusSeconds(30));
    }

    private static UserAccount newAccount() {
        return new UserAccount("usr_1", "mei@example.com", "Mei", Role.OWNER, true, NOW);
    }
}
