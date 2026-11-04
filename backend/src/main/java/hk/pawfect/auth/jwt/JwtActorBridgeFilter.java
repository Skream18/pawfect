package hk.pawfect.auth.jwt;

import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Optional;

/**
 * Connects real sign-in to the existing controllers without changing them. They read the caller from the dev
 * header {@code X-Pawfect-Actor: ROLE:userId}; when the request carries a valid JWT, this filter replaces that
 * header with the token's own role and user id, so a signed-in user can never act as someone else.
 *
 * <p>With {@code enforceJwt} on, a request without a valid token also has any client-supplied header removed.
 *
 * <p>When given the account service, a token is only accepted while its account still exists and is enabled, so a
 * sanctioned account is refused by every API (booking included), not only by /api/auth/me. The answers match
 * /api/auth/me: 401 INVALID_TOKEN for an account that no longer exists, 403 ACCOUNT_DISABLED for a disabled one.
 *
 * <p>Created by {@code SecurityConfig}, not as a bean, so the servlet container doesn't register it twice.
 */
public class JwtActorBridgeFilter extends OncePerRequestFilter {

    /** Same value as {@code hk.pawfect.api.ActorResolver.HEADER}. */
    public static final String ACTOR_HEADER = "X-Pawfect-Actor";

    private final boolean enforceJwt;
    /** Null: the account behind a token is not looked up. */
    private final UserAccountService users;

    public JwtActorBridgeFilter(boolean enforceJwt) {
        this(enforceJwt, null);
    }

    public JwtActorBridgeFilter(boolean enforceJwt, UserAccountService users) {
        this.enforceJwt = enforceJwt;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            Jwt jwt = token.getToken();
            if (users != null && refusedAccount(jwt.getSubject(), response)) {
                return;
            }
            String actor = jwt.getClaimAsString(JwtClaims.ROLE) + ":" + jwt.getSubject();
            chain.doFilter(new ActorHeaderRequest(request, actor), response);
        } else if (enforceJwt) {
            chain.doFilter(new ActorHeaderRequest(request, null), response);
        } else {
            chain.doFilter(request, response);
        }
    }

    /** Writes the refusal and returns true when the token's account no longer exists or is disabled. */
    private boolean refusedAccount(String userId, HttpServletResponse response) throws IOException {
        Optional<UserAccount> account = users.findById(userId);
        if (account.isEmpty()) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE,
                    "Bearer error=\"invalid_token\", error_description=\"The account no longer exists\"");
            ProblemJsonSecurityHandlers.write(response, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN",
                    "This account no longer exists. Sign in again.");
            return true;
        }
        if (!account.get().isEnabled()) {
            ProblemJsonSecurityHandlers.write(response, HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED",
                    "This account has been disabled. Contact Pawfect support.");
            return true;
        }
        return false;
    }

    /** Presents {@code X-Pawfect-Actor} as the given value, or as absent when it is null. */
    static final class ActorHeaderRequest extends HttpServletRequestWrapper {

        private final String actor;

        ActorHeaderRequest(HttpServletRequest request, String actor) {
            super(request);
            this.actor = actor;
        }

        @Override
        public String getHeader(String name) {
            return isActor(name) ? actor : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if (!isActor(name)) return super.getHeaders(name);
            return actor == null ? Collections.emptyEnumeration() : Collections.enumeration(List.of(actor));
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            List<String> names = new ArrayList<>();
            Enumeration<String> original = super.getHeaderNames();
            while (original != null && original.hasMoreElements()) {
                String name = original.nextElement();
                if (!isActor(name)) names.add(name);
            }
            if (actor != null) names.add(ACTOR_HEADER);
            return Collections.enumeration(names);
        }

        private static boolean isActor(String name) {
            return ACTOR_HEADER.equalsIgnoreCase(name);
        }
    }
}
