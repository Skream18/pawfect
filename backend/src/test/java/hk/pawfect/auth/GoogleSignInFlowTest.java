package hk.pawfect.auth;

import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.auth.oauth2.SignedCookieAuthorizationRequestRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Google sign-in switched on (with test credentials), through the real security filters: the start redirects to
 * Google and sets the signed state cookie, and the ways back that don't need Google's servers end on the frontend
 * with an error code. Google's own token exchange can't run in a test, so a completed sign-in is covered by
 * GoogleLoginSuccessHandlerTest instead.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:pawfect-google;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "pawfect.auth.google.client-id=test-client-id",
        "pawfect.auth.google.client-secret=test-client-secret"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GoogleSignInFlowTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AuthProperties properties;

    @Test
    void googleIsListedOnceItIsConfigured() throws Exception {
        mvc.perform(get("/api/auth/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailPassword").value(true))
                .andExpect(jsonPath("$.google").value(true))
                .andExpect(jsonPath("$.googleAuthorizationUrl").value("/api/auth/oauth2/authorize/google"));
    }

    @Test
    void startingSignInRedirectsToGoogleWithASignedCookie() throws Exception {
        MockHttpServletResponse response = startGoogleSignIn();

        assertThat(response.getRedirectedUrl())
                .startsWith("https://accounts.google.com/o/oauth2/v2/auth")
                .contains("client_id=test-client-id")
                .contains("state=");
        Cookie cookie = response.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME);
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getValue()).contains(".");
    }

    @Test
    void cancellingOnGooglesScreenComesBackAsCancelled() throws Exception {
        MockHttpServletResponse start = startGoogleSignIn();
        Cookie cookie = start.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME);
        String state = URLDecoder.decode(UriComponentsBuilder.fromUriString(start.getRedirectedUrl()).build()
                .getQueryParams().getFirst("state"), StandardCharsets.UTF_8);

        mvc.perform(get("/api/auth/oauth2/callback/google")
                        .param("error", "access_denied")
                        .param("state", state)
                        .cookie(cookie))
                .andExpect(status().is3xxRedirection())
                .andExpect(result -> assertThat(result.getResponse().getRedirectedUrl())
                        .isEqualTo(properties.frontend().oauth2CallbackUrl() + "#error=GOOGLE_LOGIN_CANCELLED"));
    }

    @Test
    void aCallbackWithoutAStartedSignInComesBackAsExpired() throws Exception {
        mvc.perform(get("/api/auth/oauth2/callback/google")
                        .param("code", "made-up-code")
                        .param("state", "made-up-state"))
                .andExpect(status().is3xxRedirection())
                .andExpect(result -> assertThat(result.getResponse().getRedirectedUrl())
                        .isEqualTo(properties.frontend().oauth2CallbackUrl() + "#error=GOOGLE_LOGIN_EXPIRED"));
    }

    private MockHttpServletResponse startGoogleSignIn() throws Exception {
        return mvc.perform(get("/api/auth/oauth2/authorize/google").param("role", "SITTER"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse();
    }
}
