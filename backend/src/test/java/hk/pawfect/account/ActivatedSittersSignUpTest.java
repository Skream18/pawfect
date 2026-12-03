package hk.pawfect.account;

import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountRepository;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.ForbiddenException;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A sitter who signed up after the demo accounts were seeded must still be able to fill in a profile and apply. */
class ActivatedSittersSignUpTest {

    final AccountRepository accounts = mock(AccountRepository.class);
    final UserAccountRepository users = mock(UserAccountRepository.class);

    @Test
    void aSitterWhoRegisteredThroughTheAuthModulePasses() {
        when(accounts.findById("usr_1")).thenReturn(Optional.empty());
        when(users.findById("usr_1")).thenReturn(Optional.of(
                new UserAccount("usr_1", "skream@example.com", "Skream", Role.SITTER, true, Instant.now())));

        Account account = new ActivatedSitters(accounts, Optional.of(users), false).require(Actor.sitter("usr_1"));

        assertThat(account.name()).isEqualTo("Skream");
        assertThat(account.role()).isEqualTo(Role.SITTER);
        verify(accounts, never()).save(any());
    }

    @Test
    void aRegisteredOwnerOrDisabledSitterIsRefused() {
        when(accounts.findById(any())).thenReturn(Optional.empty());
        UserAccount owner = new UserAccount("usr_o", "o@example.com", "Owner", Role.OWNER, true, Instant.now());
        UserAccount disabled = new UserAccount("usr_d", "d@example.com", " ", Role.SITTER, true, Instant.now());
        disabled.disable();
        when(users.findById("usr_o")).thenReturn(Optional.of(owner));
        when(users.findById("usr_d")).thenReturn(Optional.of(disabled));
        ActivatedSitters sitters = new ActivatedSitters(accounts, Optional.of(users), true);

        assertThatThrownBy(() -> sitters.require(Actor.sitter("usr_o"))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> sitters.require(Actor.sitter("usr_d"))).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void aRegisteredSitterWithNoNameIsShownByTheirId() {
        when(accounts.findById("usr_n")).thenReturn(Optional.empty());
        when(users.findById("usr_n")).thenReturn(Optional.of(
                new UserAccount("usr_n", "n@example.com", "  ", Role.SITTER, true, Instant.now())));

        assertThat(new ActivatedSitters(accounts, Optional.of(users), false).require(Actor.sitter("usr_n")).name())
                .isEqualTo("usr_n");
    }

    @Test
    void aSitterWhoSignedUpInTheBrowserGetsAnAccountOnFirstUse() {
        when(accounts.findById("u-1a2b3")).thenReturn(Optional.empty());
        when(users.findById("u-1a2b3")).thenReturn(Optional.empty());
        when(accounts.save(any())).thenAnswer(call -> call.getArgument(0));

        Account account = new ActivatedSitters(accounts, Optional.of(users), true).require(Actor.sitter("u-1a2b3"));

        assertThat(account.activated()).isTrue();
        assertThat(account.role()).isEqualTo(Role.SITTER);
        verify(accounts).save(any());
    }

    @Test
    void withCreationOffAnUnknownSitterIsStillRefused() {
        when(accounts.findById("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new ActivatedSitters(accounts, Optional.empty(), false).require(Actor.sitter("ghost")))
                .hasMessage(ActivatedSitters.REQUIRED);
    }
}
