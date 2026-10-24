package hk.pawfect.auth;

import hk.pawfect.auth.jwt.JwtActorBridgeFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtActorBridgeFilterTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theTokenReplacesAnyActorHeaderTheClientSent() throws Exception {
        signInAs("usr_123", "SITTER");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(JwtActorBridgeFilter.ACTOR_HEADER, "ADMIN:sam");

        HttpServletRequest seen = run(new JwtActorBridgeFilter(false), request);

        assertThat(seen.getHeader("x-pawfect-actor")).isEqualTo("SITTER:usr_123");
        assertThat(Collections.list(seen.getHeaders(JwtActorBridgeFilter.ACTOR_HEADER))).containsExactly("SITTER:usr_123");
    }

    @Test
    void withoutATokenTheDevHeaderPassesThroughByDefault() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(JwtActorBridgeFilter.ACTOR_HEADER, "OWNER:mei");

        HttpServletRequest seen = run(new JwtActorBridgeFilter(false), request);

        assertThat(seen.getHeader(JwtActorBridgeFilter.ACTOR_HEADER)).isEqualTo("OWNER:mei");
    }

    @Test
    void whenEnforcedTheDevHeaderIsIgnored() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(JwtActorBridgeFilter.ACTOR_HEADER, "ADMIN:sam");
        request.addHeader("Accept", "application/json");

        HttpServletRequest seen = run(new JwtActorBridgeFilter(true), request);

        assertThat(seen.getHeader(JwtActorBridgeFilter.ACTOR_HEADER)).isNull();
        assertThat(seen.getHeaders(JwtActorBridgeFilter.ACTOR_HEADER).hasMoreElements()).isFalse();
        assertThat(Collections.list(seen.getHeaderNames())).contains("Accept").doesNotContain(JwtActorBridgeFilter.ACTOR_HEADER);
    }

    private static HttpServletRequest run(JwtActorBridgeFilter filter, MockHttpServletRequest request) throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        return (HttpServletRequest) chain.getRequest();
    }

    private static void signInAs(String userId, String role) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(userId)
                .claim("role", role)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)), userId));
    }
}
