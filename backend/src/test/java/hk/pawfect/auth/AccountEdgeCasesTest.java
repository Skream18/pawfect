package hk.pawfect.auth;

import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.mail.EmailSender;
import hk.pawfect.auth.mail.OtpEmail;
import hk.pawfect.auth.otp.OtpPurpose;
import hk.pawfect.auth.otp.OtpService;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountRepository;
import hk.pawfect.auth.user.UserAccountService;
import hk.pawfect.shared.Role;
import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The less common account situations: disabled accounts, Google-only accounts, a token for an account that no longer
 * exists, broken request bodies, and the account rules checked directly on the services. Runs against H2.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pawfect-edge;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountEdgeCasesTest {

    private static final String PASSWORD = "correct-horse-1";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserAccountService users;

    @Autowired
    private UserAccountRepository accounts;

    @Autowired
    private OtpService otp;

    @Autowired
    private JwtTokenService tokens;

    @Autowired
    private Inbox inbox;

    // ---- Through the API -------------------------------------------------------------------------------------------

    @Test
    void aDisabledAccountIsRefusedEverywhere() throws Exception {
        String email = newEmail();
        UserAccount account = users.registerWithPassword(email, Role.OWNER, "Mei", PASSWORD);
        String token = tokens.issue(account).value();
        disable(account.getId());

        login(email, PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
        // "Forgot password?" gives the usual answer but sends nothing.
        requestCode(email, "RESET_PASSWORD").andExpect(status().isAccepted());
        assertThat(inbox.codeFor(email)).isNull();
    }

    @Test
    void aGoogleOnlyAccountHasNoPasswordUntilItSetsOne() throws Exception {
        String email = newEmail();
        users.resolveGoogleUser("g-" + UUID.randomUUID(), email, true, "Ka Ho", Role.SITTER);

        login(email, "any-password-1")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));

        requestCode(email, "RESET_PASSWORD").andExpect(status().isAccepted());
        String ticket = JsonPath.read(verify(email, "RESET_PASSWORD", inbox.codeFor(email))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.ticket");
        postJson("/api/auth/password/reset", "{\"ticket\":\"" + ticket + "\",\"password\":\"" + PASSWORD + "\"}")
                .andExpect(status().isOk());

        login(email, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("SITTER"))
                .andExpect(jsonPath("$.user.googleLinked").value(true));
    }

    @Test
    void aTokenForAnAccountThatNoLongerExistsIsRefused() throws Exception {
        UserAccount ghost = new UserAccount("usr_gone_" + UUID.randomUUID().toString().replace("-", ""), newEmail(),
                "Ghost", Role.OWNER, true, Instant.now());

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.issue(ghost).value()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void aBodyThatIsNotValidJsonIsRefused() throws Exception {
        postJson("/api/auth/login", "{\"email\": oops")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        postJson("/api/auth/otp/request", "{\"email\":\"" + newEmail() + "\",\"purpose\":\"BECOME_ADMIN\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    // ---- Directly on the services ----------------------------------------------------------------------------------

    @Test
    void aMissingTicketIsABadTicket() {
        assertCode(() -> otp.redeemTicket("   ", OtpPurpose.REGISTER), "BAD_TICKET");
        assertCode(() -> otp.redeemTicket(null, OtpPurpose.RESET_PASSWORD), "BAD_TICKET");
    }

    @Test
    void aResetForAnAccountThatDoesNotExistIsABadTicket() {
        assertCode(() -> users.resetPassword(newEmail(), "new-password-1"), "BAD_TICKET");
    }

    @Test
    void signUpNeedsANameAndASelfServiceRole() {
        assertCode(() -> users.registerWithPassword(newEmail(), Role.OWNER, "  ", PASSWORD), "NAME_REQUIRED");
        assertCode(() -> users.registerWithPassword(newEmail(), Role.ADMIN, "Sam", PASSWORD), "ROLE_NOT_ALLOWED");
        assertCode(() -> users.registerWithPassword(newEmail(), null, "Sam", PASSWORD), "ROLE_NOT_ALLOWED");
        assertCode(() -> users.checkRegistrationDetails(null, PASSWORD), "NAME_REQUIRED");
    }

    @Test
    void renamingNeedsAnExistingAccountAndAName() {
        UserAccount account = users.registerWithPassword(newEmail(), Role.OWNER, "Mei", PASSWORD);

        assertCode(() -> users.rename("usr_nobody", "Mei"), "INVALID_TOKEN");
        assertCode(() -> users.rename(account.getId(), "   "), "NAME_REQUIRED");
        assertThat(users.rename(account.getId(), "  Mei   Chan ").getDisplayName()).isEqualTo("Mei Chan");
    }

    @Test
    void namesAreTidiedAndShortened() {
        UserAccount spaced = users.registerWithPassword(newEmail(), Role.OWNER, "  Wing    Chan  ", PASSWORD);
        UserAccount longName = users.registerWithPassword(newEmail(), Role.OWNER, "A".repeat(150), PASSWORD);
        String email = "ka.ho+" + UUID.randomUUID().toString().replace("-", "") + "@example.com";
        UserAccount noName = users.resolveGoogleUser("g-" + UUID.randomUUID(), email, true, null, Role.SITTER);

        assertThat(spaced.getDisplayName()).isEqualTo("Wing Chan");
        assertThat(longName.getDisplayName()).hasSize(120);
        assertThat(noName.getDisplayName()).startsWith("Ka Ho ");
    }

    @Test
    void googleMustIdentifyTheAccount() {
        assertCode(() -> users.resolveGoogleUser(" ", newEmail(), true, "Mei", Role.OWNER), "GOOGLE_LOGIN_FAILED");
        assertCode(() -> users.resolveGoogleUser(null, newEmail(), true, "Mei", Role.OWNER), "GOOGLE_LOGIN_FAILED");
    }

    @Test
    void aDisabledGoogleAccountCannotSignIn() {
        String subject = "g-" + UUID.randomUUID();
        UserAccount account = users.resolveGoogleUser(subject, newEmail(), true, "Mei", Role.OWNER);
        disable(account.getId());

        assertCode(() -> users.resolveGoogleUser(subject, account.getEmail(), true, "Mei", Role.OWNER), "ACCOUNT_DISABLED");
    }

    // ---- Helpers ---------------------------------------------------------------------------------------------------

    private void disable(String userId) {
        UserAccount stored = accounts.findById(userId).orElseThrow();
        stored.disable();
        accounts.save(stored);
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private ResultActions requestCode(String email, String purpose) throws Exception {
        return postJson("/api/auth/otp/request", "{\"email\":\"" + email + "\",\"purpose\":\"" + purpose + "\"}");
    }

    private ResultActions verify(String email, String purpose, String code) throws Exception {
        return postJson("/api/auth/otp/verify",
                "{\"email\":\"" + email + "\",\"purpose\":\"" + purpose + "\",\"code\":\"" + code + "\"}");
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static void assertCode(Runnable call, String code) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo(code));
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    @TestConfiguration
    static class InboxConfig {

        @Bean
        @Primary
        Inbox accountEdgeCasesInbox() {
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
