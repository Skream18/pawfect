package hk.pawfect.auth.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** Google sign-in counts as switched on only when both the client id and the client secret are set. */
class AuthPropertiesTest {

    @Test
    void googleIsOnWithBothValues() {
        assertThat(google("client-id", "client-secret").enabled()).isTrue();
    }

    @Test
    void googleIsOffWithoutAClientId() {
        assertThat(google(null, "client-secret").enabled()).isFalse();
        assertThat(google("  ", "client-secret").enabled()).isFalse();
    }

    @Test
    void googleIsOffWithoutAClientSecret() {
        assertThat(google("client-id", null).enabled()).isFalse();
        assertThat(google("client-id", "").enabled()).isFalse();
    }

    private static AuthProperties.Google google(String clientId, String clientSecret) {
        return new AuthProperties.Google(clientId, clientSecret,
                "{baseUrl}/api/auth/oauth2/callback/{registrationId}", Duration.ofMinutes(5), true);
    }
}
