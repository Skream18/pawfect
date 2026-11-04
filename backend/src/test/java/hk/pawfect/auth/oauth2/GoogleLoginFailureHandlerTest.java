package hk.pawfect.auth.oauth2;

import hk.pawfect.auth.AuthTestProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

import static org.assertj.core.api.Assertions.assertThat;

/** When Google sign-in doesn't finish, the browser goes back to the frontend with a code it can explain. */
class GoogleLoginFailureHandlerTest {

    private static final String CALLBACK = AuthTestProperties.CALLBACK_URL;

    private final GoogleLoginFailureHandler handler = new GoogleLoginFailureHandler(AuthTestProperties.defaults());

    @Test
    void cancellingOnGooglesScreenIsReportedAsCancelled() throws Exception {
        assertThat(redirectAfter(oauthError("access_denied"))).isEqualTo(CALLBACK + "#error=GOOGLE_LOGIN_CANCELLED");
    }

    @Test
    void aMissingOrStaleStartIsReportedAsExpired() throws Exception {
        assertThat(redirectAfter(oauthError("authorization_request_not_found"))).isEqualTo(CALLBACK + "#error=GOOGLE_LOGIN_EXPIRED");
    }

    @Test
    void anyOtherGoogleErrorIsAGeneralFailure() throws Exception {
        assertThat(redirectAfter(oauthError("invalid_token_response"))).isEqualTo(CALLBACK + "#error=GOOGLE_LOGIN_FAILED");
    }

    @Test
    void aNonGoogleErrorIsAGeneralFailure() throws Exception {
        assertThat(redirectAfter(new BadCredentialsException("bad"))).isEqualTo(CALLBACK + "#error=GOOGLE_LOGIN_FAILED");
    }

    private String redirectAfter(AuthenticationException exception) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationFailure(new MockHttpServletRequest(), response, exception);
        return response.getRedirectedUrl();
    }

    private static OAuth2AuthenticationException oauthError(String code) {
        return new OAuth2AuthenticationException(new OAuth2Error(code));
    }
}
