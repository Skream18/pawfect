package hk.pawfect.auth;

import com.jayway.jsonpath.JsonPath;
import hk.pawfect.auth.mail.EmailSender;
import hk.pawfect.auth.mail.OtpEmail;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountRepository;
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
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sign-up (code, then name and password), log-in (email and password) and "Forgot password?" (code, then a new
 * password), end to end against H2, with emails captured instead of sent.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthOtpFlowTest {

    private static final String PASSWORD = "correct-horse-1";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CapturingEmailSender inbox;

    @Autowired
    private UserAccountRepository accounts;

    @Test
    void signsUpWithACodeThenANameAndPassword() throws Exception {
        String email = newEmail();

        requestCode(email, "REGISTER", "SITTER")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.codeLength").value(6));
        String code = inbox.codeFor(email);
        assertThat(code).matches("\\d{6}");

        String ticket = verify(email, "REGISTER", code)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.purpose").value("REGISTER"))
                .andReturn().getResponse().getContentAsString();
        ticket = JsonPath.read(ticket, "$.ticket");

        String body = register(ticket, "Wing Chan", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.role").value("SITTER"))
                .andExpect(jsonPath("$.user.name").value("Wing Chan"))
                .andExpect(jsonPath("$.user.emailVerified").value(true))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("SITTER"));

        // The existing booking API reads X-Pawfect-Actor; the token alone is enough because it fills that in.
        mvc.perform(get("/api/bookings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // The ticket works once.
        register(ticket, "Someone Else", PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_TICKET"));
    }

    @Test
    void aTypoInTheDetailsDoesNotUseUpTheTicket() throws Exception {
        String email = newEmail();
        String ticket = ticketFor(email, "REGISTER", "OWNER");

        register(ticket, "Mei", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
        register(ticket, " ", PASSWORD)
                .andExpect(status().isBadRequest());

        register(ticket, "Mei", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void logsInWithEmailAndPasswordOnly() throws Exception {
        String email = signUp("OWNER");

        login(email.toUpperCase(), PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("OWNER"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
        login(email, "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }

    @Test
    void anUnknownEmailGetsTheSameAnswerAsAWrongPassword() throws Exception {
        login(newEmail(), PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }

    @Test
    void locksPasswordLoginAfterFiveWrongPasswords() throws Exception {
        String email = signUp("OWNER");

        for (int i = 0; i < 5; i++) {
            login(email, "wrong-password").andExpect(status().isUnauthorized());
        }
        // Even the right password is refused while locked.
        login(email, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void resetsAForgottenPasswordWithACode() throws Exception {
        String email = signUp("SITTER");

        requestCode(email, "RESET_PASSWORD", null).andExpect(status().isAccepted());
        String ticket = JsonPath.read(verify(email, "RESET_PASSWORD", inbox.codeFor(email))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.ticket");

        resetPassword(ticket, "brand-new-password")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        login(email, PASSWORD).andExpect(status().isUnauthorized());
        login(email, "brand-new-password").andExpect(status().isOk());
        resetPassword(ticket, "another-password")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_TICKET"));
    }

    @Test
    void aResetAlsoUnlocksTheAccount() throws Exception {
        String email = signUp("OWNER");
        for (int i = 0; i < 5; i++) {
            login(email, "wrong-password");
        }

        resetPassword(ticketFor(email, "RESET_PASSWORD", null), "fresh-password-9").andExpect(status().isOk());

        login(email, "fresh-password-9").andExpect(status().isOk());
    }

    @Test
    void doesNotRevealWhetherAResetEmailHasAnAccount() throws Exception {
        String email = newEmail();

        requestCode(email, "RESET_PASSWORD", null).andExpect(status().isAccepted());

        assertThat(inbox.codeFor(email)).isNull();
        verify(email, "RESET_PASSWORD", "123456")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NO_CODE"));
    }

    @Test
    void aSignUpTicketCannotResetAPassword() throws Exception {
        String email = newEmail();
        String ticket = ticketFor(email, "REGISTER", "OWNER");

        resetPassword(ticket, "whatever-password")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_TICKET"));
    }

    @Test
    void oneEmailHasOneRole() throws Exception {
        String email = signUp("OWNER");

        requestCode(email, "REGISTER", "OWNER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
        requestCode(email, "REGISTER", "SITTER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN_OTHER_ROLE"));
    }

    @Test
    void adminsCannotSignThemselvesUp() throws Exception {
        requestCode(newEmail(), "REGISTER", "ADMIN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ROLE_NOT_ALLOWED"));
    }

    @Test
    void locksTheCodeAfterFiveWrongGuesses() throws Exception {
        String email = newEmail();
        requestCode(email, "REGISTER", "OWNER").andExpect(status().isAccepted());
        String wrong = inbox.codeFor(email).equals("000000") ? "111111" : "000000";

        for (int remaining = 4; remaining >= 1; remaining--) {
            verify(email, "REGISTER", wrong)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("BAD_CODE"))
                    .andExpect(jsonPath("$.attemptsRemaining").value(remaining));
        }
        verify(email, "REGISTER", wrong)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_TRIES"));

        // Even the right code no longer works.
        verify(email, "REGISTER", inbox.codeFor(email))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NO_CODE"));
    }

    @Test
    void makesYouWaitBeforeResending() throws Exception {
        String email = newEmail();
        requestCode(email, "REGISTER", "OWNER").andExpect(status().isAccepted());

        requestCode(email, "REGISTER", "OWNER")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("RESEND_TOO_SOON"));
    }

    @Test
    void rejectsMalformedInput() throws Exception {
        requestCode("not-an-email", "REGISTER", "OWNER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_EMAIL"));
        verify(newEmail(), "REGISTER", "12ab")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void meNeedsAValidToken() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void existingDevHeaderStillWorksWithoutAToken() throws Exception {
        mvc.perform(get("/api/bookings").header("X-Pawfect-Actor", "OWNER:mei"))
                .andExpect(status().isOk());
    }

    @Test
    void listsTheAvailableProviders() throws Exception {
        mvc.perform(get("/api/auth/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailPassword").value(true))
                .andExpect(jsonPath("$.google").value(false));
    }

    // ---- Black-box system tests of the remaining use case scenarios (HTTP only) -------------------------------------

    @Test
    void aSignedInUserChangesTheirName() throws Exception {
        String token = tokenOf(signUp("OWNER"));

        mvc.perform(patch("/api/auth/me").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Mei Chan\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mei Chan"));

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mei Chan"));
    }

    @Test
    void aSignedInUserRefreshesTheirToken() throws Exception {
        String email = signUp("SITTER");

        String body = mvc.perform(post("/api/auth/token/refresh").header("Authorization", "Bearer " + tokenOf(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        String refreshed = JsonPath.read(body, "$.accessToken");

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + refreshed))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("SITTER"));
    }

    @Test
    void anAdminCreatedByPawfectChoosesAPasswordThenLogsIn() throws Exception {
        // Precondition from AUTH.md: Pawfect creates the admin account directly in the database.
        String email = newEmail();
        accounts.saveAndFlush(new UserAccount("usr_admin_" + UUID.randomUUID().toString().replace("-", ""), email,
                "Sam", Role.ADMIN, true, Instant.now()));

        // From here on, only what the admin does through the API.
        requestCode(email, "RESET_PASSWORD", null).andExpect(status().isAccepted());
        String ticket = JsonPath.read(verify(email, "RESET_PASSWORD", inbox.codeFor(email))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.ticket");
        resetPassword(ticket, "admin-password-1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));

        login(email, "admin-password-1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    /** Logs in with {@link #PASSWORD} and returns the access token. */
    private String tokenOf(String email) throws Exception {
        String body = login(email, PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    /** Signs up a new account with {@link #PASSWORD} and returns its email. */
    private String signUp(String role) throws Exception {
        String email = newEmail();
        register(ticketFor(email, "REGISTER", role), "Test Person", PASSWORD).andExpect(status().isOk());
        return email;
    }

    private String ticketFor(String email, String purpose, String role) throws Exception {
        requestCode(email, purpose, role).andExpect(status().isAccepted());
        String body = verify(email, purpose, inbox.codeFor(email))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.ticket");
    }

    private ResultActions requestCode(String email, String purpose, String role) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"purpose\":\"" + purpose + "\""
                + (role == null ? "" : ",\"role\":\"" + role + "\"") + "}";
        return postJson("/api/auth/otp/request", body);
    }

    private ResultActions verify(String email, String purpose, String code) throws Exception {
        return postJson("/api/auth/otp/verify",
                "{\"email\":\"" + email + "\",\"purpose\":\"" + purpose + "\",\"code\":\"" + code + "\"}");
    }

    private ResultActions register(String ticket, String name, String password) throws Exception {
        return postJson("/api/auth/register",
                "{\"ticket\":\"" + ticket + "\",\"name\":\"" + name + "\",\"password\":\"" + password + "\"}");
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private ResultActions resetPassword(String ticket, String password) throws Exception {
        return postJson("/api/auth/password/reset", "{\"ticket\":\"" + ticket + "\",\"password\":\"" + password + "\"}");
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    @TestConfiguration
    static class CapturingEmailConfig {

        @Bean
        @Primary
        CapturingEmailSender capturingEmailSender() {
            return new CapturingEmailSender();
        }
    }

    /** Keeps the latest code per address instead of sending it. */
    static class CapturingEmailSender implements EmailSender {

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
