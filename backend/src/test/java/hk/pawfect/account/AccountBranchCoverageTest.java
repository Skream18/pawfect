package hk.pawfect.account;

import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Account validation and the activated-sitter check at their edges. */
class AccountBranchCoverageTest {

    final MemoryAccounts accounts = new MemoryAccounts();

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

    // ---- ActivatedSitters -----------------------------------------------------------------------------------

    @Test
    void onlyAnActivatedSitterAccountPasses() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei", Role.OWNER, "h"));
        accounts.save(Account.activated("ivy", "ivy@demo.pawfect.hk", "Ivy", Role.SITTER, "h"));
        accounts.save(Account.reconstitute("joe", "joe@demo.pawfect.hk", "Joe", Role.SITTER, "h", false));
        ActivatedSitters sitters = new ActivatedSitters(accounts);

        assertThat(sitters.require(Actor.sitter("ivy")).role()).isEqualTo(Role.SITTER);
        assertThatThrownBy(() -> sitters.require(Actor.sitter("mei"))).hasMessage(ActivatedSitters.REQUIRED);
        assertThatThrownBy(() -> sitters.require(Actor.sitter("joe"))).hasMessage(ActivatedSitters.REQUIRED);
        assertThatThrownBy(() -> sitters.require(Actor.sitter("ghost"))).hasMessage(ActivatedSitters.REQUIRED);
        assertThatThrownBy(() -> sitters.require(Actor.owner("mei"))).hasMessage("Only a pet sitter can do that");
    }

    private static final class MemoryAccounts implements AccountRepository {
        private final Map<String, Account> byId = new HashMap<>();

        @Override
        public Account save(Account account) {
            byId.put(account.id(), account);
            return account;
        }

        @Override
        public Optional<Account> findById(String id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<Account> findByEmail(String email) {
            String normalized = Account.normalizeEmail(email);
            return byId.values().stream().filter(account -> account.email().equals(normalized)).findFirst();
        }
    }
}
