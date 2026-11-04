package hk.pawfect.auth;

import hk.pawfect.auth.config.AuthKeys;
import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.auth.oauth2.SignedCookieAuthorizationRequestRepository;
import hk.pawfect.shared.Role;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SignedCookieAuthorizationRequestRepositoryTest {

    private final AuthProperties properties = new AuthProperties(false,
            new AuthProperties.Jwt(Base64.getEncoder().encodeToString(new byte[48]), "pawfect", "pawfect-app", Duration.ofHours(1)),
            new AuthProperties.Otp(6, Duration.ofMinutes(10), 5, Duration.ofSeconds(30), 5, Duration.ofHours(24)),
            new AuthProperties.Password(8, 10, 5, Duration.ofMinutes(15), Duration.ofMinutes(30)),
            new AuthProperties.Mail("log", "", "no-reply@pawfect.hk", "Pawfect", "", false),
            new AuthProperties.Google("id", "secret", "{baseUrl}/api/auth/oauth2/callback/{registrationId}", Duration.ofMinutes(5), true),
            new AuthProperties.Frontend("http://localhost:5173/auth/callback", List.of("http://localhost:5173")));

    private final SignedCookieAuthorizationRequestRepository repository =
            new SignedCookieAuthorizationRequestRepository(new AuthKeys(properties), properties, new AuthTime());

    @Test
    void roundTripsTheRequestAndTheChosenRole() {
        OAuth2AuthorizationRequest original = authorizationRequest();
        Cookie cookie = save(original, "sitter");

        MockHttpServletRequest callback = callback(cookie, original.getState());
        MockHttpServletResponse response = new MockHttpServletResponse();
        OAuth2AuthorizationRequest restored = repository.removeAuthorizationRequest(callback, response);

        assertThat(restored).isNotNull();
        assertThat(restored.getState()).isEqualTo(original.getState());
        assertThat(restored.getClientId()).isEqualTo(original.getClientId());
        assertThat(restored.getRedirectUri()).isEqualTo(original.getRedirectUri());
        assertThat(restored.getScopes()).isEqualTo(original.getScopes());
        assertThat(restored.getAdditionalParameters()).containsEntry("nonce", "hashed-nonce");
        assertThat(restored.<String>getAttribute("registration_id")).isEqualTo("google");
        assertThat(restored.<String>getAttribute("nonce")).isEqualTo("raw-nonce");
        assertThat(callback.getAttribute(SignedCookieAuthorizationRequestRepository.REQUESTED_ROLE_ATTRIBUTE)).isEqualTo(Role.SITTER);
        assertThat(response.getHeader("Set-Cookie")).contains("Max-Age=0");
    }

    @Test
    void ignoresATamperedCookie() {
        OAuth2AuthorizationRequest original = authorizationRequest();
        Cookie cookie = save(original, null);
        String value = cookie.getValue();
        char last = value.charAt(value.length() - 1);
        Cookie tampered = new Cookie(cookie.getName(), value.substring(0, value.length() - 1) + (last == 'A' ? 'B' : 'A'));

        assertThat(repository.loadAuthorizationRequest(callback(tampered, original.getState()))).isNull();
    }

    @Test
    void ignoresAMismatchedState() {
        OAuth2AuthorizationRequest original = authorizationRequest();
        Cookie cookie = save(original, null);

        assertThat(repository.loadAuthorizationRequest(callback(cookie, "someone-elses-state"))).isNull();
    }

    @Test
    void adminCannotBeChosenAsARole() {
        OAuth2AuthorizationRequest original = authorizationRequest();
        Cookie cookie = save(original, "ADMIN");
        MockHttpServletRequest callback = callback(cookie, original.getState());

        repository.removeAuthorizationRequest(callback, new MockHttpServletResponse());

        assertThat(callback.getAttribute(SignedCookieAuthorizationRequestRepository.REQUESTED_ROLE_ATTRIBUTE)).isNull();
    }

    private Cookie save(OAuth2AuthorizationRequest request, String role) {
        MockHttpServletRequest start = new MockHttpServletRequest("GET", "/api/auth/oauth2/authorize/google");
        if (role != null) start.setParameter("role", role);
        MockHttpServletResponse response = new MockHttpServletResponse();
        repository.saveAuthorizationRequest(request, start, response);
        Cookie cookie = response.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME);
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isTrue();
        return cookie;
    }

    private static MockHttpServletRequest callback(Cookie cookie, String state) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/oauth2/callback/google");
        request.setCookies(cookie);
        request.setParameter("state", state);
        request.setParameter("code", "auth-code");
        return request;
    }

    private static OAuth2AuthorizationRequest authorizationRequest() {
        return OAuth2AuthorizationRequest.authorizationCode()
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .clientId("client-id")
                .redirectUri("http://localhost:8080/api/auth/oauth2/callback/google")
                .scopes(Set.of("openid", "profile", "email"))
                .state("state-123")
                .additionalParameters(Map.of("nonce", "hashed-nonce"))
                .attributes(Map.of("registration_id", "google", "nonce", "raw-nonce"))
                .build();
    }
}
