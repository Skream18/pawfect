package hk.pawfect.auth.oauth2;

import hk.pawfect.auth.config.AuthProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

import java.io.IOException;

/** Sends the browser back to the frontend with {@code #error=CODE} when Google sign-in doesn't complete. */
public class GoogleLoginFailureHandler implements AuthenticationFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(GoogleLoginFailureHandler.class);

    private final String callbackUrl;

    public GoogleLoginFailureHandler(AuthProperties properties) {
        this.callbackUrl = properties.frontend().oauth2CallbackUrl();
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        String code = "GOOGLE_LOGIN_FAILED";
        if (exception instanceof OAuth2AuthenticationException oauth) {
            String error = oauth.getError().getErrorCode();
            if ("access_denied".equals(error)) code = "GOOGLE_LOGIN_CANCELLED";
            else if ("authorization_request_not_found".equals(error)) code = "GOOGLE_LOGIN_EXPIRED";
            log.info("Google sign-in failed: {}", error);
        } else {
            log.warn("Google sign-in failed: {}", exception.getMessage());
        }
        response.sendRedirect(FrontendRedirects.error(callbackUrl, code));
    }
}
