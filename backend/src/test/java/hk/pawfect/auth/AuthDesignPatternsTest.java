package hk.pawfect.auth;

import hk.pawfect.auth.command.Invoker;
import hk.pawfect.auth.command.UserController;
import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.mail.EmailSender;
import hk.pawfect.auth.mail.OtpEmail;
import hk.pawfect.auth.provider.AuthenticationProviders;
import hk.pawfect.auth.provider.AuthenticationService;
import hk.pawfect.auth.provider.EmailAuth;
import hk.pawfect.auth.provider.EmailPasswordCredentials;
import hk.pawfect.auth.provider.GoogleAuth;
import hk.pawfect.auth.provider.ThirdPartyCredentials;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountService;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The design of the report wired together in the running application: the AuthenticationService providers
 * (section 4.2.4), the Singleton UserController and Invoker (4.3.2, 4.3.3), the UserController's operations for other
 * modules, and token refresh. Runs against H2.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pawfect-design;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthDesignPatternsTest {

    private static final String PASSWORD = "correct-horse-1";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserController userController;

    @Autowired
    private Invoker invoker;

    @Autowired
    private AuthenticationProviders providers;

    @Autowired
    private UserAccountService users;

    @Autowired
    private JwtTokenService tokens;

    @Autowired
    private Inbox inbox;

    // ---- 4.2.4 Interface Segregation: AuthenticationService, EmailAuth, GoogleAuth ---------------------------------

    @Test
    void emailAndGoogleAreTheRegisteredProviders() {
        assertThat(providers.names()).containsExactlyInAnyOrder("email", "google");
        assertThat(providers.get("email")).isInstanceOf(EmailAuth.class);
        assertThat(providers.get("google")).isInstanceOf(GoogleAuth.class);
    }

    @Test
    void anyProviderCanBeUsedThroughTheSameInterface() {
        String email = newEmail();
        users.registerWithPassword(email, Role.OWNER, "Mei", PASSWORD);
        AuthenticationService byEmail = providers.get("email");
        AuthenticationService byGoogle = providers.get("google");

        assertThat(byEmail.authenticate(new EmailPasswordCredentials(email, PASSWORD)).account().getEmail()).isEqualTo(email);
        assertThat(byGoogle.authenticate(new ThirdPartyCredentials("google", "g-" + UUID.randomUUID(), newEmail(), true, "Ka Ho", Role.SITTER))
                .account().getRole()).isEqualTo(Role.SITTER);
    }

    @Test
    void aProviderRefusesCredentialsMeantForAnother() {
        assertThatThrownBy(() -> providers.get("email").authenticate(
                new ThirdPartyCredentials("google", "g-1", newEmail(), true, "Mei", Role.OWNER)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> providers.get("google").authenticate(new EmailPasswordCredentials(newEmail(), PASSWORD)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void credentialsNeverPrintThePassword() {
        assertThat(new EmailPasswordCredentials("mei@example.com", PASSWORD).toString()).doesNotContain(PASSWORD);
    }

    // ---- 4.3.2 / 4.3.3 Singletons ----------------------------------------------------------------------------------

    @Test
    void theUserControllerAndInvokerAreSingletons() {
        assertThat(UserController.getInstance()).isSameAs(userController);
        assertThat(Invoker.getInstance()).isSameAs(invoker);
    }

    @Test
    void theInvokerRecordsEveryRequestItRuns() throws Exception {
        String email = newEmail();
        users.registerWithPassword(email, Role.OWNER, "Mei", PASSWORD);

        login(email, PASSWORD).andExpect(status().isOk());

        assertThat(invoker.getHistory()).last().asString().endsWith(" CmdLogin");
    }

    // ---- 4.3.2 UserController operations for other modules ---------------------------------------------------------

    @Test
    void findsUsersByIdAndEmail() {
        String email = newEmail();
        UserAccount account = users.registerWithPassword(email, Role.SITTER, "Wing", PASSWORD);

        assertThat(userController.getUserById(account.getId())).isPresent();
        assertThat(userController.getUser(email.toUpperCase())).isPresent();
        assertThat(userController.getProfile(account.getId()).getDisplayName()).isEqualTo("Wing");
        assertThat(userController.getUserList()).extracting(UserAccount::getEmail).contains(email);
        assertThatThrownBy(() -> userController.getProfile("usr_nobody"))
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo("USER_NOT_FOUND"));
    }

    @Test
    void retrievePasswordEmailsAResetCode() {
        String email = newEmail();
        users.registerWithPassword(email, Role.OWNER, "Mei", PASSWORD);

        userController.retrievePassword(email);

        assertThat(inbox.codeFor(email)).matches("\\d{6}");
    }

    @Test
    void aSanctionedUserCanNoLongerSignIn() throws Exception {
        String email = newEmail();
        UserAccount account = users.registerWithPassword(email, Role.OWNER, "Mei", PASSWORD);

        userController.issueSanction(account.getId(), "Upheld safety report");

        assertThat(userController.getProfile(account.getId()).isEnabled()).isFalse();
        login(email, PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
        assertThatThrownBy(() -> userController.issueSanction("usr_nobody", "test"))
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo("USER_NOT_FOUND"));
    }

    // ---- Token refresh (4.2.4 refreshToken) ------------------------------------------------------------------------

    @Test
    void aSignedInUserCanRefreshTheirToken() throws Exception {
        UserAccount account = users.registerWithPassword(newEmail(), Role.SITTER, "Wing", PASSWORD);

        mvc.perform(post("/api/auth/token/refresh").header("Authorization", "Bearer " + tokens.issue(account).value()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(account.getId()));
    }

    @Test
    void refreshingNeedsAToken() throws Exception {
        mvc.perform(post("/api/auth/token/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    // ---- Helpers ---------------------------------------------------------------------------------------------------

    private org.springframework.test.web.servlet.ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    @TestConfiguration
    static class InboxConfig {

        @Bean
        @Primary
        Inbox designPatternsInbox() {
            return new Inbox();
        }
    }

    /** Keeps the latest code per address instead of sending it. */
    static class Inbox implements EmailSender {

        private final Map<String, String> latest = new ConcurrentHashMap<>();

        @Override
        public void sendOtp(OtpEmail email) {
            latest.put(email.to(), email.code());
        }

        String codeFor(String email) {
            return latest.get(email);
        }
    }
}
