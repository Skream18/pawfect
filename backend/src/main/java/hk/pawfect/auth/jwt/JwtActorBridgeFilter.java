package hk.pawfect.auth.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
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

/**
 * Connects real sign-in to the existing controllers without changing them. They read the caller from the dev
 * header {@code X-Pawfect-Actor: ROLE:userId}; when the request carries a valid JWT, this filter replaces that
 * header with the token's own role and user id, so a signed-in user can never act as someone else.
 *
 * <p>With {@code enforceJwt} on, a request without a valid token also has any client-supplied header removed.
 *
 * <p>Created by {@code SecurityConfig}, not as a bean, so the servlet container doesn't register it twice.
 */
public class JwtActorBridgeFilter extends OncePerRequestFilter {

    /** Same value as {@code hk.pawfect.api.ActorResolver.HEADER}. */
    public static final String ACTOR_HEADER = "X-Pawfect-Actor";

    private final boolean enforceJwt;

    public JwtActorBridgeFilter(boolean enforceJwt) {
        this.enforceJwt = enforceJwt;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            Jwt jwt = token.getToken();
            String actor = jwt.getClaimAsString(JwtClaims.ROLE) + ":" + jwt.getSubject();
            chain.doFilter(new ActorHeaderRequest(request, actor), response);
        } else if (enforceJwt) {
            chain.doFilter(new ActorHeaderRequest(request, null), response);
        } else {
            chain.doFilter(request, response);
        }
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
