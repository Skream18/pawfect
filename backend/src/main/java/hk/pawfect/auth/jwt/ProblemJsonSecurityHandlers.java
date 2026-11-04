package hk.pawfect.auth.jwt;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 401 and 403 responses in the same RFC 9457 problem shape the rest of the API uses (with a {@code code}),
 * instead of an HTML login redirect.
 */
public final class ProblemJsonSecurityHandlers {

    private ProblemJsonSecurityHandlers() {
    }

    public static AuthenticationEntryPoint authenticationEntryPoint() {
        return (HttpServletRequest request, HttpServletResponse response, AuthenticationException e) -> {
            boolean badToken = e instanceof InvalidBearerTokenException;
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, badToken
                    ? "Bearer error=\"invalid_token\", error_description=\"The access token is invalid or has expired\""
                    : "Bearer");
            write(response, HttpStatus.UNAUTHORIZED, badToken ? "INVALID_TOKEN" : "UNAUTHENTICATED",
                    badToken ? "The access token is invalid or has expired. Sign in again."
                            : "Sign in first: send Authorization: Bearer <token>.");
        };
    }

    public static AccessDeniedHandler accessDeniedHandler() {
        return (HttpServletRequest request, HttpServletResponse response, AccessDeniedException e) ->
                write(response, HttpStatus.FORBIDDEN, "FORBIDDEN", "Your account can't do this.");
    }

    /** Writes one problem response; also used by {@link JwtActorBridgeFilter} to refuse a disabled account's token. */
    static void write(HttpServletResponse response, HttpStatus status, String code, String detail) throws IOException {
        if (response.isCommitted()) return;
        response.setStatus(status.value());
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + status.getReasonPhrase()
                + "\",\"status\":" + status.value()
                + ",\"detail\":\"" + detail + "\",\"code\":\"" + code + "\"}");
    }
}
