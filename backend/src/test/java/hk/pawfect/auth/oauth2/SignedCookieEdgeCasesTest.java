package hk.pawfect.auth.oauth2;

import hk.pawfect.auth.AuthTestProperties;
import hk.pawfect.auth.AuthTime;
import hk.pawfect.auth.config.AuthKeys;
import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.shared.Role;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Google sign-in state cookie when something is missing, late or wrong. Every case must give "no request"
 * (sign-in fails safely) and never an exception. Complements SignedCookieAuthorizationRequestRepositoryTest.
 */
class SignedCookieEdgeCasesTest {

    private static final String COOKIE = SignedCookieAuthorizationRequestRepository.COOKIE_NAME;

    private final AuthProperties properties = AuthTestProperties.builder().google("client-id", "client-secret").build();
    private final AuthKeys keys = new AuthKeys(properties);
    private final SignedCookieAuthorizationRequestRepository repository =
            new SignedCookieAuthorizationRequestRepository(keys, properties, new AuthTime());

    @Test
    void noCookiesMeansNoRequest() {
        MockHttpServletRequest callback = callbackWithState("state-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(repository.loadAuthorizationRequest(callback)).isNull();
        assertThat(repository.removeAuthorizationRequest(callback, response)).isNull();
        assertThat(response.getHeader("Set-Cookie")).contains(COOKIE + "=").contains("Max-Age=0");
    }

    @Test
    void otherCookiesAreIgnored() {
        assertThat(repository.loadAuthorizationRequest(callback(new Cookie("JSESSIONID", "abc"), "state-123"))).isNull();
    }

    @Test
    void aValueWithoutASignatureIsIgnored() {
        for (String value : new String[]{"no-dot-at-all", ".starts-with-dot", "ends-with-dot."}) {
            assertThat(repository.loadAuthorizationRequest(callback(new Cookie(COOKIE, value), "state-123")))
                    .as(value)
                    .isNull();
        }
    }

    @Test
    void anExpiredCookieIsIgnored() {
        Cookie cookie = save(authorizationRequest());
        AuthTime sixMinutesLater = new AuthTime() {
            @Override
            public Instant now() {
                return super.now().plus(Duration.ofMinutes(6));
            }
        };
        SignedCookieAuthorizationRequestRepository later =
                new SignedCookieAuthorizationRequestRepository(keys, properties, sixMinutesLater);

        assertThat(repository.loadAuthorizationRequest(callback(cookie, "state-123"))).isNotNull();
        assertThat(later.loadAuthorizationRequest(callback(cookie, "state-123"))).isNull();
    }

    @Test
    void aCallbackWithoutStateIsIgnored() {
        Cookie cookie = save(authorizationRequest());
        MockHttpServletRequest noState = new MockHttpServletRequest("GET", "/api/auth/oauth2/callback/google");
        noState.setCookies(cookie);

        assertThat(repository.loadAuthorizationRequest(noState)).isNull();
        assertThat(repository.removeAuthorizationRequest(noState, new MockHttpServletResponse())).isNull();
    }

    @Test
    void correctlySignedButBrokenContentIsIgnored() {
        long future = Instant.now().plusSeconds(300).getEpochSecond();

        // Not Base64 at all.
        assertThat(load(signedRaw("@@@@"))).isNull();
        // A field without "=".
        assertThat(load(signed("not-a-field"))).isNull();
        // An expiry that isn't a number.
        assertThat(load(signed("exp=soon&state=state-123"))).isNull();
        // No Google address or client id, so the request can't be rebuilt.
        assertThat(load(signed("exp=" + future + "&state=state-123"))).isNull();
    }

    @Test
    void savingNothingClearsTheCookie() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.saveAuthorizationRequest(null, new MockHttpServletRequest(), response);

        assertThat(response.getHeader("Set-Cookie")).contains(COOKIE + "=").contains("Max-Age=0").contains("HttpOnly");
    }

    @Test
    void onlyOwnerOrSitterCanBeRequested() {
        assertThat(SignedCookieAuthorizationRequestRepository.parseSelfServiceRole(" owner ")).isEqualTo(Role.OWNER);
        assertThat(SignedCookieAuthorizationRequestRepository.parseSelfServiceRole("Sitter")).isEqualTo(Role.SITTER);
        assertThat(SignedCookieAuthorizationRequestRepository.parseSelfServiceRole(null)).isNull();
        assertThat(SignedCookieAuthorizationRequestRepository.parseSelfServiceRole("   ")).isNull();
        assertThat(SignedCookieAuthorizationRequestRepository.parseSelfServiceRole("ADMIN")).isNull();
        assertThat(SignedCookieAuthorizationRequestRepository.parseSelfServiceRole("cat")).isNull();
    }

    private OAuth2AuthorizationRequest load(Cookie cookie) {
        return repository.loadAuthorizationRequest(callback(cookie, "state-123"));
    }

    /** A cookie whose signature is right, built from raw "key=value&..." fields. */
    private Cookie signed(String fields) {
        return signedRaw(Base64.getUrlEncoder().withoutPadding().encodeToString(fields.getBytes(StandardCharsets.UTF_8)));
    }

    private Cookie signedRaw(String payload) {
        String signature = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(AuthKeys.hmac(keys.cookieSigningKey(), payload.getBytes(StandardCharsets.US_ASCII)));
        return new Cookie(COOKIE, payload + "." + signature);
    }

    private Cookie save(OAuth2AuthorizationRequest request) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        repository.saveAuthorizationRequest(request, new MockHttpServletRequest("GET", "/api/auth/oauth2/authorize/google"), response);
        return response.getCookie(COOKIE);
    }

    private static MockHttpServletRequest callback(Cookie cookie, String state) {
        MockHttpServletRequest request = callbackWithState(state);
        request.setCookies(cookie);
        return request;
    }

    private static MockHttpServletRequest callbackWithState(String state) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/oauth2/callback/google");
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
                .attributes(Map.of("registration_id", "google"))
                .build();
    }
}
