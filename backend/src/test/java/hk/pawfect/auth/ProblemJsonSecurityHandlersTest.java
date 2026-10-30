package hk.pawfect.auth;

import hk.pawfect.auth.jwt.ProblemJsonSecurityHandlers;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import static org.assertj.core.api.Assertions.assertThat;

/** 401 and 403 answers in the API's JSON problem format, with a code the frontend can act on. */
class ProblemJsonSecurityHandlersTest {

    @Test
    void noTokenIsUnauthenticated() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        ProblemJsonSecurityHandlers.authenticationEntryPoint()
                .commence(new MockHttpServletRequest(), response, new InsufficientAuthenticationException("no token"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("Bearer");
        assertThat(response.getContentAsString()).contains("\"code\":\"UNAUTHENTICATED\"");
    }

    @Test
    void aBadTokenIsInvalidToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        ProblemJsonSecurityHandlers.authenticationEntryPoint()
                .commence(new MockHttpServletRequest(), response, new InvalidBearerTokenException("expired"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader("WWW-Authenticate")).contains("error=\"invalid_token\"");
        assertThat(response.getContentAsString()).contains("\"code\":\"INVALID_TOKEN\"");
    }

    @Test
    void aSignedInUserWithoutPermissionIsForbidden() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        ProblemJsonSecurityHandlers.accessDeniedHandler()
                .handle(new MockHttpServletRequest(), response, new AccessDeniedException("admins only"));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getContentAsString()).contains("\"status\":403").contains("\"code\":\"FORBIDDEN\"");
    }

    @Test
    void aResponseAlreadySentIsLeftAlone() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCommitted(true);

        ProblemJsonSecurityHandlers.accessDeniedHandler()
                .handle(new MockHttpServletRequest(), response, new AccessDeniedException("admins only"));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEmpty();
    }
}
