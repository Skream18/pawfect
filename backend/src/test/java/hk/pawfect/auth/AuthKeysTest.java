package hk.pawfect.auth;

import hk.pawfect.auth.config.AuthKeys;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The master secret's rules, and the separate keys derived from it. */
class AuthKeysTest {

    @Test
    void refusesASecretShorterThan32Bytes() {
        String short16 = Base64.getEncoder().encodeToString(new byte[16]);
        assertThatThrownBy(() -> new AuthKeys(AuthTestProperties.withSecret(short16)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesASecretThatIsNotBase64() {
        assertThatThrownBy(() -> new AuthKeys(AuthTestProperties.withSecret("not base64 !!")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theSameSecretAlwaysGivesTheSameKeys() {
        AuthKeys first = new AuthKeys(AuthTestProperties.defaults());
        AuthKeys second = new AuthKeys(AuthTestProperties.defaults());

        assertThat(first.jwtSigningKey().getEncoded()).isEqualTo(second.jwtSigningKey().getEncoded());
    }

    @Test
    void eachPurposeGetsItsOwnKey() {
        AuthKeys keys = new AuthKeys(AuthTestProperties.defaults());

        assertThat(keys.jwtSigningKey().getEncoded())
                .isNotEqualTo(keys.otpHashingKey().getEncoded())
                .isNotEqualTo(keys.cookieSigningKey().getEncoded());
        assertThat(keys.otpHashingKey().getEncoded()).isNotEqualTo(keys.cookieSigningKey().getEncoded());
    }

    @Test
    void aMissingSecretAlsoFallsBackToARandomKey() {
        AuthKeys first = new AuthKeys(AuthTestProperties.withSecret(null));
        AuthKeys second = new AuthKeys(AuthTestProperties.withSecret(null));

        assertThat(first.jwtSigningKey().getEncoded()).hasSize(32).isNotEqualTo(second.jwtSigningKey().getEncoded());
    }

    @Test
    void aBlankSecretFallsBackToARandomKeyPerProcess() {
        AuthKeys first = new AuthKeys(AuthTestProperties.withSecret(""));
        AuthKeys second = new AuthKeys(AuthTestProperties.withSecret(""));

        assertThat(first.jwtSigningKey().getEncoded()).isNotEqualTo(second.jwtSigningKey().getEncoded());
    }
}
