package hk.pawfect.auth.oauth2;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;

/** Google's own access token is never kept on the server, so nothing can be loaded back. */
class StatelessAuthorizedClientRepositoryTest {

    @Test
    void neverStoresGooglesToken() {
        StatelessAuthorizedClientRepository repository = new StatelessAuthorizedClientRepository();
        TestingAuthenticationToken user = new TestingAuthenticationToken("usr_1", "n/a");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        repository.saveAuthorizedClient(null, user, request, response);

        assertThat((Object) repository.loadAuthorizedClient("google", user, request)).isNull();
        repository.removeAuthorizedClient("google", user, request, response);
        assertThat(response.getCookies()).isEmpty();
        assertThat(request.getSession(false)).isNull();
    }
}
