package hk.pawfect.auth;

import hk.pawfect.auth.user.PasswordPolicy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** White-box unit test of the password rules: at least 8 characters, not only spaces, at most 72 bytes (BCrypt's limit). */
class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy(AuthTestProperties.defaults());

    @Test
    void acceptsExactlyEightCharacters() {
        assertThatCode(() -> policy.check("abcdefgh")).doesNotThrowAnyException();
    }

    @Test
    void refusesSevenCharacters() {
        assertWeak("abcdefg");
    }

    @Test
    void refusesAMissingPassword() {
        assertWeak(null);
    }

    @Test
    void refusesOnlySpaces() {
        assertWeak("        ");
    }

    @Test
    void acceptsExactly72Bytes() {
        assertThatCode(() -> policy.check("a".repeat(72))).doesNotThrowAnyException();
    }

    @Test
    void refuses73Bytes() {
        assertWeak("a".repeat(73));
    }

    @Test
    void countsBytesNotCharacters() {
        // 37 characters, but "\u00e9" (e with an accent) is 2 bytes in UTF-8, so 74 bytes: BCrypt would silently cut it, so it is refused.
        assertWeak("\u00e9".repeat(37));
    }

    private void assertWeak(String password) {
        assertThatThrownBy(() -> policy.check(password))
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo("WEAK_PASSWORD"));
    }
}
