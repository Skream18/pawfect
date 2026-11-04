package hk.pawfect.auth.provider;

import hk.pawfect.auth.AuthException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The registry of sign-in providers: new providers plug in by name (Open-Closed Principle). */
class AuthenticationProvidersTest {

    @Test
    void aNewProviderIsFoundByItsName() {
        AuthenticationService facebook = new FakeProvider("facebook");

        AuthenticationProviders providers = new AuthenticationProviders(List.of(facebook));

        assertThat(providers.get("facebook")).isSameAs(facebook);
        assertThat(providers.names()).containsExactly("facebook");
    }

    @Test
    void anUnknownProviderIsNotSupported() {
        AuthenticationProviders providers = new AuthenticationProviders(List.of(new FakeProvider("email")));

        assertThatThrownBy(() -> providers.get("twitter"))
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo("PROVIDER_NOT_SUPPORTED"));
    }

    @Test
    void twoProvidersCannotShareAName() {
        assertThatThrownBy(() -> new AuthenticationProviders(List.of(new FakeProvider("email"), new FakeProvider("email"))))
                .isInstanceOf(IllegalStateException.class);
    }

    /** A provider that does nothing, standing in for a future one such as FacebookAuth. */
    private record FakeProvider(String name) implements AuthenticationService {

        @Override
        public AuthResult authenticate(Credentials credentials) {
            return null;
        }

        @Override
        public AuthResult refreshToken(String userId) {
            return null;
        }

        @Override
        public String getProviderName() {
            return name;
        }
    }
}
