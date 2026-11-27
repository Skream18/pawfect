package hk.pawfect.auth;

import hk.pawfect.auth.command.UserController;
import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountService;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Production mode: with {@code pawfect.auth.enforce-jwt=true} every /api/** call needs a valid token, and the old
 * X-Pawfect-Actor header alone no longer works. The sign-in endpoints stay open. Also checks which browser origins
 * may call the API (CORS); the second allowed origin is deliberately blank and must be ignored.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:pawfect-enforced;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "pawfect.auth.enforce-jwt=true",
        "pawfect.auth.frontend.allowed-origins[0]=http://localhost:5173",
        "pawfect.auth.frontend.allowed-origins[1]="})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EnforcedJwtModeTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserAccountService users;

    @Autowired
    private JwtTokenService tokens;

    @Autowired
    private UserController userController;

    @Test
    void theApiRefusesACallWithoutAToken() throws Exception {
        mvc.perform(get("/api/bookings"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void theOldDevHeaderAloneIsNoLongerEnough() throws Exception {
        mvc.perform(get("/api/bookings").header("X-Pawfect-Actor", "ADMIN:sam"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void theApiAcceptsAValidToken() throws Exception {
        UserAccount owner = users.registerWithPassword("user-" + UUID.randomUUID() + "@example.com", Role.OWNER,
                "Mei", "correct-horse-1");

        mvc.perform(get("/api/bookings").header("Authorization", "Bearer " + tokens.issue(owner).value()))
                .andExpect(status().isOk());
    }

    @Test
    void signInEndpointsStayOpen() throws Exception {
        mvc.perform(get("/api/auth/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailPassword").value(true));
    }

    @Test
    void theFrontendOriginMayCallTheApi() throws Exception {
        mvc.perform(options("/api/bookings")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void anyOtherOriginIsRefused() throws Exception {
        mvc.perform(options("/api/bookings")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    /**
     * Integration of subsystems (authentication and booking), checking for omitted functionality: a sanctioned
     * account's token must stop working everywhere, not only on /api/auth/me. If the authentication subsystem assumes
     * the booking subsystem checks this and the booking subsystem assumes the opposite, no module does it.
     */
    @Test
    void aSanctionedUsersTokenIsRefusedByTheBookingApi() throws Exception {
        UserAccount owner = users.registerWithPassword("user-" + UUID.randomUUID() + "@example.com", Role.OWNER,
                "Mei", "correct-horse-1");
        String token = tokens.issue(owner).value();

        userController.issueSanction(owner.getId(), "Upheld safety report");

        mvc.perform(get("/api/bookings").header("Authorization", "Bearer " + token))
                .andExpect(result -> assertThat(result.getResponse().getStatus())
                        .as("status for a sanctioned account's token on /api/bookings")
                        .isIn(401, 403));
    }
}
