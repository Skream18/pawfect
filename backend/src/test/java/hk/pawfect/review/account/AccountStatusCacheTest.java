package hk.pawfect.review.account;

import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.persistence.AccountEntity;
import hk.pawfect.review.persistence.AccountRepository;
import hk.pawfect.shared.Actor;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Every API request asks whether the caller is suspended, so the answer is remembered for a few seconds. */
class AccountStatusCacheTest {

    private final AccountRepository accounts = mock(AccountRepository.class);

    private static AccountEntity row(String id, boolean suspended) {
        AccountEntity entity = new AccountEntity();
        entity.id = id;
        entity.suspended = suspended;
        return entity;
    }

    @Test
    void theDatabaseIsAskedOnceWhileTheAnswerIsRemembered() {
        when(accounts.findById("mei")).thenReturn(Optional.of(row("mei", false)));
        AccountStatus status = new AccountStatus(accounts, Duration.ofSeconds(30));

        assertThat(status.suspended("mei")).isFalse();
        assertThat(status.suspended("mei")).isFalse();
        assertThat(status.suspended("mei")).isFalse();

        verify(accounts, times(1)).findById("mei");
    }

    @Test
    void anAccountWithNoRowIsNotSuspendedAndIsRememberedToo() {
        when(accounts.findById("new")).thenReturn(Optional.empty());
        AccountStatus status = new AccountStatus(accounts, Duration.ofSeconds(30));

        assertThat(status.suspended("new")).isFalse();
        assertThat(status.suspended("new")).isFalse();

        verify(accounts, times(1)).findById("new");
    }

    @Test
    void forgettingAnAccountMakesTheNextAnswerComeFromTheDatabase() {
        when(accounts.findById("kit")).thenReturn(Optional.of(row("kit", false)), Optional.of(row("kit", true)));
        AccountStatus status = new AccountStatus(accounts, Duration.ofSeconds(30));

        assertThat(status.suspended("kit")).isFalse();
        status.forget("kit");

        assertThat(status.suspended("kit")).isTrue();
        verify(accounts, times(2)).findById("kit");
    }

    @Test
    void aZeroDurationTurnsTheMemoryOff() {
        when(accounts.findById("ada")).thenReturn(Optional.of(row("ada", false)), Optional.of(row("ada", true)));
        AccountStatus status = new AccountStatus(accounts, Duration.ZERO);

        assertThat(status.suspended("ada")).isFalse();
        assertThat(status.suspended("ada")).isTrue();
    }

    @Test
    void anExpiredAnswerIsAskedForAgain() throws InterruptedException {
        when(accounts.findById("ivy")).thenReturn(Optional.of(row("ivy", false)), Optional.of(row("ivy", true)));
        AccountStatus status = new AccountStatus(accounts, Duration.ofMillis(20));

        assertThat(status.suspended("ivy")).isFalse();
        Thread.sleep(60);

        assertThat(status.suspended("ivy")).isTrue();
    }

    @Test
    void requireActiveRefusesASuspendedAccountAndRequireAdminRefusesOtherRoles() {
        when(accounts.findById("tom")).thenReturn(Optional.of(row("tom", true)));
        when(accounts.findById("mei")).thenReturn(Optional.of(row("mei", false)));
        when(accounts.findById("sam")).thenReturn(Optional.of(row("sam", false)));
        AccountStatus status = new AccountStatus(accounts, Duration.ofSeconds(30));

        assertThatThrownBy(() -> status.requireActive(Actor.sitter("tom"))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(() -> status.requireAdmin(Actor.owner("mei"))).isInstanceOf(ReviewProblem.class);
        status.requireAdmin(Actor.admin("sam"));
    }
}
