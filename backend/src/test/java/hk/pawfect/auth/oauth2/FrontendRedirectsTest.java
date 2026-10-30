package hk.pawfect.auth.oauth2;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The return URL after Google: values go in the #fragment, encoded, replacing any fragment already there. */
class FrontendRedirectsTest {

    @Test
    void putsTheValuesInTheFragmentInOrder() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("access_token", "abc.def");
        values.put("role", "OWNER");

        assertThat(FrontendRedirects.withFragment("http://localhost:5173/auth/callback", values))
                .isEqualTo("http://localhost:5173/auth/callback#access_token=abc.def&role=OWNER");
    }

    @Test
    void replacesAFragmentAlreadyInTheConfiguredUrl() {
        assertThat(FrontendRedirects.error("http://localhost:5173/auth/callback#old", "GOOGLE_LOGIN_FAILED"))
                .isEqualTo("http://localhost:5173/auth/callback#error=GOOGLE_LOGIN_FAILED");
    }

    @Test
    void encodesValuesSoTheyCannotAddFields() {
        assertThat(FrontendRedirects.error("http://x.hk/cb", "A B&role=ADMIN"))
                .isEqualTo("http://x.hk/cb#error=A+B%26role%3DADMIN");
    }
}
