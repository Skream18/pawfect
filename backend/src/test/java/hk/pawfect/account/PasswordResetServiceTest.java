package hk.pawfect.account;

import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordResetServiceTest {

    static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");
    static final Pattern CODE = Pattern.compile("\\b(\\d{6})\\b");

    final PasswordEncoder passwords = new BCryptPasswordEncoder();
    final MemoryAccounts accounts = new MemoryAccounts();
    final MemoryCodes codes = new MemoryCodes();
    final MemoryMail mail = new MemoryMail();
    final PasswordResetService service = new PasswordResetService(accounts, codes, mail, passwords);

    @Test
    void anUnknownEmailGetsTheSameReplyAndNoMail() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei Lam", Role.OWNER, passwords.encode("old-password")));

        assertThat(service.request("nobody@demo.pawfect.hk", NOW)).isEqualTo(PasswordResetService.REQUESTED);
        assertThat(service.request("mei@demo.pawfect.hk", NOW)).isEqualTo(PasswordResetService.REQUESTED);
        assertThat(mail.bodies).hasSize(1);
    }

    @Test
    void aWrongCodeSaysToTryAgainAndTheFifthFailureLocksTheCode() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei Lam", Role.OWNER, passwords.encode("old-password")));
        service.request("mei@demo.pawfect.hk", NOW);

        String wrong = code().equals("000000") ? "000001" : "000000";
        for (int attempt = 0; attempt < PasswordResetService.MAX_TRIES; attempt++) {
            assertThatThrownBy(() -> service.confirm("mei@demo.pawfect.hk", wrong, "new-password", NOW))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage(PasswordResetService.INVALID_CODE);
        }
        assertThatThrownBy(() -> service.confirm("mei@demo.pawfect.hk", wrong, "new-password", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(PasswordResetService.TOO_MANY_TRIES);
    }

    @Test
    void confirmingSetsTheNewPasswordAndUsesTheCodeUp() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei Lam", Role.OWNER, passwords.encode("old-password")));
        service.request("Mei@Demo.pawfect.hk", NOW);

        service.confirm("mei@demo.pawfect.hk", code(), "new-password", NOW);

        assertThat(passwords.matches("new-password", accounts.findById("mei").orElseThrow().passwordHash())).isTrue();
        assertThatThrownBy(() -> service.confirm("mei@demo.pawfect.hk", code(), "another-password", NOW))
                .hasMessage(PasswordResetService.INVALID_CODE);
    }

    @Test
    void aSecondRequestInsideThirtySecondsDoesNotReplaceTheCode() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei Lam", Role.OWNER, passwords.encode("old-password")));
        service.request("mei@demo.pawfect.hk", NOW);
        String first = code();

        service.request("mei@demo.pawfect.hk", NOW.plusSeconds(10));

        assertThat(mail.bodies).hasSize(1);
        service.confirm("mei@demo.pawfect.hk", first, "new-password", NOW.plusSeconds(10));
    }

    @Test
    void aLaterRequestReplacesThePreviousCode() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei Lam", Role.OWNER, passwords.encode("old-password")));
        service.request("mei@demo.pawfect.hk", NOW);
        String first = code();

        service.request("mei@demo.pawfect.hk", NOW.plusSeconds(31));

        assertThat(mail.bodies).hasSize(2);
        assertThatThrownBy(() -> service.confirm("mei@demo.pawfect.hk", first, "new-password", NOW.plusSeconds(31)))
                .hasMessage(PasswordResetService.INVALID_CODE);
        service.confirm("mei@demo.pawfect.hk", code(), "new-password", NOW.plusSeconds(31));
    }

    @Test
    void anExpiredCodeIsRejected() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei Lam", Role.OWNER, passwords.encode("old-password")));
        service.request("mei@demo.pawfect.hk", NOW);

        assertThatThrownBy(() -> service.confirm("mei@demo.pawfect.hk", code(), "new-password",
                NOW.plus(PasswordResetService.CODE_TTL).plusSeconds(1)))
                .hasMessage(PasswordResetService.EXPIRED);
    }

    @Test
    void aShortPasswordIsRejected() {
        accounts.save(Account.activated("mei", "mei@demo.pawfect.hk", "Mei Lam", Role.OWNER, passwords.encode("old-password")));
        service.request("mei@demo.pawfect.hk", NOW);

        assertThatThrownBy(() -> service.confirm("mei@demo.pawfect.hk", code(), "short", NOW))
                .hasMessage(PasswordResetService.WEAK_PASSWORD);
    }

    private String code() {
        Matcher matcher = CODE.matcher(mail.bodies.getLast());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    static final class MemoryAccounts implements AccountRepository {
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

    static final class MemoryCodes implements PasswordResetCodeRepository {
        private final Map<String, PasswordResetCode> byId = new HashMap<>();

        @Override
        public PasswordResetCode save(PasswordResetCode code) {
            byId.put(code.id(), code);
            return code;
        }

        @Override
        public Optional<PasswordResetCode> findActive(String accountId) {
            return byId.values().stream()
                    .filter(code -> code.accountId().equals(accountId) && !code.consumed())
                    .max(Comparator.comparing(PasswordResetCode::sentAt));
        }

        @Override
        public void invalidateActive(String accountId) {
            byId.values().stream()
                    .filter(code -> code.accountId().equals(accountId) && !code.consumed())
                    .forEach(PasswordResetCode::consume);
        }
    }

    static final class MemoryMail implements MailSender {
        final List<String> bodies = new ArrayList<>();

        @Override
        public void send(String to, String subject, String body) {
            bodies.add(body);
        }
    }
}
