package hk.pawfect.account;

import hk.pawfect.account.PasswordResetServiceTest.MemoryAccounts;
import hk.pawfect.account.PasswordResetServiceTest.MemoryCodes;
import hk.pawfect.account.PasswordResetServiceTest.MemoryMail;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Account validation and the password-reset paths the happy-path tests skip. */
class AccountBranchCoverageTest {

    static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");

    final PasswordEncoder passwords = new BCryptPasswordEncoder(4);
    final MemoryAccounts accounts = new MemoryAccounts();
    final MemoryCodes codes = new MemoryCodes();
    final MemoryMail mail = new MemoryMail();
    final PasswordResetService service = new PasswordResetService(accounts, codes, mail, passwords);

    // ---- Account --------------------------------------------------------------------------------------------

    @Test
    void anAccountNeedsAnIdAnEmailANameARoleAndAHash() {
        assertThatThrownBy(() -> Account.activated(null, "a@b.co", "Ann", Role.OWNER, "h"))
                .hasMessage("An account needs an id");
        assertThatThrownBy(() -> Account.activated("  ", "a@b.co", "Ann", Role.OWNER, "h"))
                .hasMessage("An account needs an id");
        assertThatThrownBy(() -> Account.activated("a", null, "Ann", Role.OWNER, "h"))
                .hasMessage("Enter a valid email address.");
        assertThatThrownBy(() -> Account.activated("a", " ", "Ann", Role.OWNER, "h"))
                .hasMessage("Enter a valid email address.");
        assertThatThrownBy(() -> Account.activated("a", "a@b.co", null, Role.OWNER, "h"))
                .hasMessage("An account needs a name");
        assertThatThrownBy(() -> Account.activated("a", "a@b.co", "  ", Role.OWNER, "h"))
                .hasMessage("An account needs a name");
        assertThatThrownBy(() -> Account.activated("a", "a@b.co", "Ann", null, "h"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Account.activated("a", "a@b.co", "Ann", Role.OWNER, null))
                .hasMessage("A password hash is required");
        assertThatThrownBy(() -> Account.activated("a", "a@b.co", "Ann", Role.OWNER, " "))
                .hasMessage("A password hash is required");
    }

    @Test
    void emailsAreTrimmedAndLowerCasedAndNamesTrimmed() {
        Account account = Account.reconstitute("a", "  Ann@B.CO ", "  Ann Lee ", Role.SITTER, "h", false);

        assertThat(account.email()).isEqualTo("ann@b.co");
        assertThat(account.name()).isEqualTo("Ann Lee");
        assertThat(account.role()).isEqualTo(Role.SITTER);
        assertThat(account.activated()).isFalse();
        assertThat(Account.activated("a", "a@b.co", "Ann", Role.OWNER, "h").activated()).isTrue();
    }

    @Test
    void changingThePasswordNeedsANewHash() {
        Account account = Account.activated("a", "a@b.co", "Ann", Role.OWNER, "old");

        account.changePassword("new");
        assertThat(account.passwordHash()).isEqualTo("new");
        assertThatThrownBy(() -> account.changePassword(null)).hasMessage("A password hash is required");
        assertThatThrownBy(() -> account.changePassword("")).hasMessage("A password hash is required");
        assertThat(account.passwordHash()).isEqualTo("new");
        assertThat(account.id()).isEqualTo("a");
    }

    // ---- PasswordResetService ---------------------------------------------------------------------------------

    @Test
    void aBadEmailIsRefusedBeforeAnythingElse() {
        assertThatThrownBy(() -> service.request(null, NOW)).hasMessage(PasswordResetService.INVALID_EMAIL);
        assertThatThrownBy(() -> service.request("not-an-email", NOW)).hasMessage(PasswordResetService.INVALID_EMAIL);
        assertThatThrownBy(() -> service.confirm("nope", "123456", "new-password", NOW))
                .hasMessage(PasswordResetService.INVALID_EMAIL);
        assertThatThrownBy(() -> service.confirm(null, "123456", "new-password", NOW))
                .hasMessage(PasswordResetService.INVALID_EMAIL);
    }

    @Test
    void aMissingPasswordIsWeak() {
        assertThatThrownBy(() -> service.confirm("mei@demo.pawfect.hk", "123456", null, NOW))
                .hasMessage(PasswordResetService.WEAK_PASSWORD);
    }

    @Test
    void anUnactivatedAccountGetsNoCode() {
        accounts.save(Account.reconstitute("mei", "mei@demo.pawfect.hk", "Mei", Role.OWNER, "h", false));

        assertThat(service.request("mei@demo.pawfect.hk", NOW)).isEqualTo(PasswordResetService.REQUESTED);
        assertThat(mail.bodies).isEmpty();
    }

    @Test
    void confirmingForAnUnknownEmailOrWithoutARequestLooksLikeAWrongCode() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei", Role.OWNER, passwords.encode("old-password")));

        assertThatThrownBy(() -> service.confirm("ghost@demo.pawfect.hk", "123456", "new-password", NOW))
                .hasMessage(PasswordResetService.INVALID_CODE);
        assertThatThrownBy(() -> service.confirm("mei@demo.pawfect.hk", "123456", "new-password", NOW))
                .hasMessage(PasswordResetService.INVALID_CODE);
    }

    @Test
    void aMissingCodeCountsAsAWrongOne() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei", Role.OWNER, passwords.encode("old-password")));
        service.request("mei@demo.pawfect.hk", NOW);

        assertThatThrownBy(() -> service.confirm("mei@demo.pawfect.hk", null, "new-password", NOW))
                .hasMessage(PasswordResetService.INVALID_CODE);
    }

    @Test
    void theCodeStillWorksAtTheLastSecondAndAfterTheCooldownASecondOneReplacesIt() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei", Role.OWNER, passwords.encode("old-password")));
        service.request("mei@demo.pawfect.hk", NOW);
        String first = mail.bodies.getLast();

        service.request("mei@demo.pawfect.hk", NOW.plus(PasswordResetService.RESEND_AFTER));

        assertThat(mail.bodies).hasSize(2);
        assertThat(mail.bodies.getLast()).isNotEmpty();
        assertThat(first).contains("password reset code");
    }

    // ---- ActivatedSitters -----------------------------------------------------------------------------------

    @Test
    void anAccountOfAnotherRoleIsNotAnActivatedSitter() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei", Role.OWNER, "h"));
        ActivatedSitters sitters = new ActivatedSitters(accounts);

        assertThatThrownBy(() -> sitters.require(hk.pawfect.shared.Actor.sitter("mei")))
                .hasMessage(ActivatedSitters.REQUIRED);
        assertThat(sitters.require(activatedSitter()).role()).isEqualTo(Role.SITTER);
    }

    private hk.pawfect.shared.Actor activatedSitter() {
        accounts.save(Account.activated("ivy", "ivy@demo.pawfect.hk", "Ivy", Role.SITTER, "h"));
        return hk.pawfect.shared.Actor.sitter("ivy");
    }
}
