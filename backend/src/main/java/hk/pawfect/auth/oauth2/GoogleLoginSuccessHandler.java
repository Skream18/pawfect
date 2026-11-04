package hk.pawfect.auth.oauth2;

import hk.pawfect.auth.AuthException;
import hk.pawfect.auth.command.CmdLogin;
import hk.pawfect.auth.command.Invoker;
import hk.pawfect.auth.command.UserController;
import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.provider.AuthResult;
import hk.pawfect.auth.provider.GoogleAuth;
import hk.pawfect.auth.provider.ThirdPartyCredentials;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.shared.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Google confirmed who the person is: find or create their Pawfect account, sign a Pawfect JWT and send the
 * browser back to the frontend with the token in the URL fragment. Pawfect's own JWT, not Google's token, is
 * what the app then uses for every API call.
 */
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(GoogleLoginSuccessHandler.class);

    private final Invoker invoker;
    private final UserController userController;
    private final String callbackUrl;

    public GoogleLoginSuccessHandler(Invoker invoker, UserController userController, AuthProperties properties) {
        this.invoker = invoker;
        this.userController = userController;
        this.callbackUrl = properties.frontend().oauth2CallbackUrl();
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        // Pawfect's JWT is the session from here on; nothing about the Google login is kept server-side.
        SecurityContextHolder.clearContext();

        if (!(authentication instanceof OAuth2AuthenticationToken google)
                || !"google".equals(google.getAuthorizedClientRegistrationId())) {
            response.sendRedirect(FrontendRedirects.error(callbackUrl, "GOOGLE_LOGIN_FAILED"));
            return;
        }

        OAuth2User principal = google.getPrincipal();
        String subject = principal.getAttribute("sub");
        String email = principal.getAttribute("email");
        String name = principal.getAttribute("name");
        boolean emailVerified = isTrue(principal.getAttribute("email_verified"));
        Role requestedRole = request.getAttribute(SignedCookieAuthorizationRequestRepository.REQUESTED_ROLE_ATTRIBUTE) instanceof Role r ? r : null;

        try {
            // Report 5.1.2: the third-party log-in goes through the Invoker and CmdLogin like any other log-in.
            AuthResult result = invoker.execute(new CmdLogin(userController,
                    new ThirdPartyCredentials(GoogleAuth.PROVIDER_NAME, subject, email, emailVerified, name, requestedRole)));
            UserAccount account = result.account();
            JwtTokenService.IssuedToken token = result.token();
            Map<String, String> fragment = new LinkedHashMap<>();
            fragment.put("access_token", token.value());
            fragment.put("token_type", "Bearer");
            fragment.put("expires_in", Long.toString(token.expiresInSeconds()));
            fragment.put("role", account.getRole().name());
            response.sendRedirect(FrontendRedirects.withFragment(callbackUrl, fragment));
        } catch (AuthException e) {
            log.info("Google sign-in refused: {}", e.code());
            response.sendRedirect(FrontendRedirects.error(callbackUrl, e.code()));
        }
    }

    private static boolean isTrue(Object value) {
        return Boolean.TRUE.equals(value) || (value instanceof String s && Boolean.parseBoolean(s));
    }
}
