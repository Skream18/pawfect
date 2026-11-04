package hk.pawfect.auth;

import hk.pawfect.auth.command.Invoker;
import hk.pawfect.auth.command.UserController;
import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.auth.oauth2.GoogleLoginSuccessHandler;
import hk.pawfect.auth.oauth2.SignedCookieAuthorizationRequestRepository;
import hk.pawfect.auth.user.UserAccountService;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What happens after Google confirms who someone is: the Pawfect account is found or created, and the browser is
 * sent back to the frontend with a Pawfect token (or an error code) in the URL fragment. Uses the real account
 * service and token service against H2; only Google's answer is simulated.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pawfect-accounts;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GoogleLoginSuccessHandlerTest {

    @Autowired
    private UserAccountService users;

    @Autowired
    private Invoker invoker;

    @Autowired
    private UserController userController;

    @Autowired
    private AuthProperties properties;

    @Autowired
    private JwtDecoder decoder;

    @Test
    void createsTheAccountAndSendsAPawfectTokenBack() throws Exception {
        String email = newEmail();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SignedCookieAuthorizationRequestRepository.REQUESTED_ROLE_ATTRIBUTE, Role.SITTER);
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("google-user", "n/a"));

        // Google sometimes sends email_verified as the text "true" rather than a boolean.
        String url = redirectAfter(request, google("g-" + UUID.randomUUID(), email, "true", "Ka Ho", "google"));

        assertThat(url).startsWith(properties.frontend().oauth2CallbackUrl() + "#access_token=");
        Map<String, String> fragment = fragmentOf(url);
        assertThat(fragment).containsEntry("token_type", "Bearer").containsEntry("role", "SITTER");
        assertThat(Long.parseLong(fragment.get("expires_in"))).isPositive();
        Jwt jwt = decoder.decode(fragment.get("access_token"));
        assertThat(jwt.getClaimAsString("email")).isEqualTo(email);
        assertThat(jwt.getClaimAsString("role")).isEqualTo("SITTER");
        assertThat(users.findByEmail(email)).isPresent();
        // Nothing about the Google login is kept on the server.
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void aSignInThatIsNotFromOAuth2IsRefused() throws Exception {
        String url = redirectAfter(new MockHttpServletRequest(), new TestingAuthenticationToken("someone", "n/a"));

        assertThat(url).isEqualTo(properties.frontend().oauth2CallbackUrl() + "#error=GOOGLE_LOGIN_FAILED");
    }

    @Test
    void aSignInFromAnotherProviderIsRefused() throws Exception {
        String url = redirectAfter(new MockHttpServletRequest(), google("gh-1", newEmail(), true, "Mei", "github"));

        assertThat(url).isEqualTo(properties.frontend().oauth2CallbackUrl() + "#error=GOOGLE_LOGIN_FAILED");
    }

    @Test
    void anAccountRuleFailureIsPassedToTheFrontend() throws Exception {
        String email = newEmail();

        String url = redirectAfter(new MockHttpServletRequest(), google("g-" + UUID.randomUUID(), email, false, "Mei", "google"));

        assertThat(url).isEqualTo(properties.frontend().oauth2CallbackUrl() + "#error=EMAIL_NOT_VERIFIED");
        assertThat(users.findByEmail(email)).isEmpty();
    }

    @Test
    void aNewGoogleUserWithoutAChosenRoleIsAskedToChooseOne() throws Exception {
        String url = redirectAfter(new MockHttpServletRequest(), google("g-" + UUID.randomUUID(), newEmail(), true, "Mei", "google"));

        assertThat(url).isEqualTo(properties.frontend().oauth2CallbackUrl() + "#error=ROLE_REQUIRED");
    }

    private String redirectAfter(MockHttpServletRequest request, Authentication authentication) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new GoogleLoginSuccessHandler(invoker, userController, properties).onAuthenticationSuccess(request, response, authentication);
        return response.getRedirectedUrl();
    }

    private static OAuth2AuthenticationToken google(String subject, String email, Object emailVerified, String name,
                                                    String registrationId) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("sub", subject);
        attributes.put("email", email);
        attributes.put("email_verified", emailVerified);
        attributes.put("name", name);
        DefaultOAuth2User user = new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("OAUTH2_USER")), attributes, "sub");
        return new OAuth2AuthenticationToken(user, user.getAuthorities(), registrationId);
    }

    private static Map<String, String> fragmentOf(String url) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String pair : url.substring(url.indexOf('#') + 1).split("&")) {
            int eq = pair.indexOf('=');
            values.put(pair.substring(0, eq), URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
        }
        return values;
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }
}
