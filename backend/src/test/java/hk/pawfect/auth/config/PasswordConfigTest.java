package hk.pawfect.auth.config;

import hk.pawfect.auth.AuthTestProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** White-box unit test of the BCrypt work factor: 10 to 16 is allowed, 9 and 17 stop the app from starting. */
class PasswordConfigTest {

    private final PasswordConfig config = new PasswordConfig();

    @Test
    void refusesAStrengthBelowTen() {
        assertThatThrownBy(() -> config.pawfectPasswordEncoder(AuthTestProperties.builder().bcryptStrength(9).build()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("between 10 and 16");
    }

    @Test
    void refusesAStrengthAboveSixteen() {
        assertThatThrownBy(() -> config.pawfectPasswordEncoder(AuthTestProperties.builder().bcryptStrength(17).build()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void storesOnlyAHashThatMatchesTheRightPassword() {
        PasswordEncoder encoder = config.pawfectPasswordEncoder(AuthTestProperties.builder().bcryptStrength(10).build());

        String hash = encoder.encode("correct-horse-1");

        assertThat(hash).startsWith("$2").doesNotContain("correct-horse-1");
        assertThat(encoder.matches("correct-horse-1", hash)).isTrue();
        assertThat(encoder.matches("wrong-password", hash)).isFalse();
    }
}
