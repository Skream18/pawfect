package hk.pawfect.auth;

import com.jayway.jsonpath.JsonPath;
import hk.pawfect.auth.command.UserController;
import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.mail.EmailSender;
import hk.pawfect.auth.mail.OtpEmail;
import hk.pawfect.auth.otp.OtpPurpose;
import hk.pawfect.auth.otp.OtpService;
import hk.pawfect.auth.provider.AuthResult;
import hk.pawfect.auth.provider.AuthenticationProviders;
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
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test of the authentication components, one section per bug type commonly found in integration testing
 * (CS3383 Week 8, section 4). Bottom-up: the classes underneath (AuthKeys, OtpCodes, PasswordPolicy, UserAccount, ...)
 * already have their own tests, so they are used for real here. Test drivers: these JUnit methods and MockMvc.
 * Test stub: {@link Inbox}, which replaces the email sender and counts what it is asked to send. Runs against H2.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pawfect-bugtypes;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationBugTypesTest {

    private static final String PASSWORD = "correct-horse-1";
    private static final long TOLERANCE_SECONDS = 10;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private Inbox inbox;

    @Autowired
    private OtpService otp;

    @Autowired
    private UserAccountService users;

    @Autowired
    private UserController userController;

    @Autowired
    private AuthenticationProviders providers;

    @Autowired
    private JwtTokenService tokens;

    // ---- 1. Inconsistent interpretation of parameters or values (units) --------------------------------------------

    @Test
    void codeAndTicketTimesAreTheConfiguredMinutes() throws Exception {
        String email = newEmail();

        Instant before = Instant.now();
        String sent = requestCode(email, "REGISTER", "OWNER")
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        // A code lives 10 minutes and can be resent after 30 seconds (not 10 seconds, not 30 minutes).
        assertAbout(instantAt(sent, "$.expiresAt"), before, Duration.ofMinutes(10));
        assertAbout(instantAt(sent, "$.resendAt"), before, Duration.ofSeconds(30));

        String verified = verify(email, "REGISTER", inbox.codeFor(email))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // A ticket lives 30 minutes.
        assertAbout(instantAt(verified, "$.expiresAt"), Instant.now(), Duration.ofMinutes(30));

        String registered = register(JsonPath.read(verified, "$.ticket"), "Mei", PASSWORD)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // expiresIn is in seconds, and agrees with expiresAt.
        assertThat(((Number) JsonPath.read(registered, "$.expiresIn")).longValue()).isEqualTo(3600);
        assertAbout(instantAt(registered, "$.expiresAt"), Instant.now(), Duration.ofHours(1));
    }

    @Test
    void aLockWaitIsSentInSeconds() throws Exception {
        String email = signUp();
        for (int i = 0; i < 5; i++) {
            login(email, "wrong-password").andExpect(status().isUnauthorized());
        }

        String retryAfter = login(email, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andReturn().getResponse().getHeader("Retry-After");

        // A 15-minute lock is at most 900 seconds (not 15, and not 900000 milliseconds).
        assertThat(Long.parseLong(retryAfter)).isBetween(1L, 900L);
    }

    // ---- 2. Violations of value domains, capacity or size limits ---------------------------------------------------

    @Test
    void passwordLimitsAgreeBetweenTheRequestAndTheRules() throws Exception {
        String ticket = ticketFor(newEmail(), "REGISTER", "OWNER");

        // 73 bytes: the request allows it (up to 128), the password rules refuse it (BCrypt's 72-byte limit).
        register(ticket, "Mei", "a".repeat(73))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
        // 129 characters: refused by the request itself.
        register(ticket, "Mei", "a".repeat(129))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        // Neither refusal used up the ticket.
        register(ticket, "Mei", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void nameLimitsAgreeBetweenTheRequestAndTheAccount() throws Exception {
        String ticket = ticketFor(newEmail(), "REGISTER", "SITTER");

        register(ticket, "A".repeat(121), PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        // 120 characters is the longest name both the request and the account accept, and it is kept whole.
        String body = register(ticket, "A".repeat(120), PASSWORD)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat((String) JsonPath.read(body, "$.user.name")).hasSize(120);
    }

    // ---- 3. Side effects on parameters or resources / data race -----------------------------------------------------

    @Test
    void aTicketUsedTwiceAtOnceWorksOnlyOnce() throws Exception {
        String ticket = ticketFor(newEmail(), "REGISTER", "OWNER");

        List<Boolean> results = atTheSameTime(
                () -> otp.redeemTicket(ticket, OtpPurpose.REGISTER),
                () -> otp.redeemTicket(ticket, OtpPurpose.REGISTER));

        assertThat(results).containsExactlyInAnyOrder(true, false);
    }

    @Test
    void twoSignUpsForTheSameEmailAtOnceMakeOneAccount() throws Exception {
        String email = newEmail();

        List<Boolean> results = atTheSameTime(
                () -> users.registerWithPassword(email, Role.OWNER, "Mei", PASSWORD),
                () -> users.registerWithPassword(email, Role.OWNER, "Mei", PASSWORD));

        assertThat(results).containsExactlyInAnyOrder(true, false);
        assertThat(users.findByEmail(email)).isPresent();
    }

    // ---- 4. Omitted or misunderstood functionality (done by no module, or done more than once) ---------------------

    @Test
    void oneRequestSendsExactlyOneEmail() throws Exception {
        String email = newEmail();

        requestCode(email, "REGISTER", "OWNER").andExpect(status().isAccepted());

        assertThat(inbox.sentTo(email)).isEqualTo(1);
    }

    @Test
    void eachWrongPasswordIsCountedOnce() throws Exception {
        String email = signUp();

        // If two modules each counted the same wrong password, the account would lock after 3 tries instead of 5.
        for (int i = 0; i < 4; i++) {
            login(email, "wrong-password").andExpect(status().isUnauthorized());
        }

        login(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void aSanctionedAccountCannotRefreshItsToken() throws Exception {
        UserAccount account = users.registerWithPassword(newEmail(), Role.OWNER, "Mei", PASSWORD);
        String token = tokens.issue(account).value();

        userController.issueSanction(account.getId(), "Upheld safety report");

        mvc.perform(post("/api/auth/token/refresh").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
    }

    // ---- 5. Dynamic mismatches (polymorphic calls through inheritance) ----------------------------------------------

    @Test
    void aGoogleOnlyAccountRefreshesThroughTheSharedBaseClass() throws Exception {
        // Refresh always goes through EmailAuth's inherited refreshToken, even for an account that has no password.
        UserAccount account = users.resolveGoogleUser("g-" + UUID.randomUUID(), newEmail(), true, "Ka Ho", Role.SITTER);

        mvc.perform(post("/api/auth/token/refresh").header("Authorization", "Bearer " + tokens.issue(account).value()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(account.getId()))
                .andExpect(jsonPath("$.user.googleLinked").value(true));
    }

    @Test
    void everyProviderRefreshesTheSameAccount() {
        UserAccount account = users.registerWithPassword(newEmail(), Role.OWNER, "Mei", PASSWORD);

        AuthResult byEmail = providers.get("email").refreshToken(account.getId());
        AuthResult byGoogle = providers.get("google").refreshToken(account.getId());

        assertThat(byEmail.account().getId()).isEqualTo(account.getId());
        assertThat(byGoogle.account().getId()).isEqualTo(account.getId());
        assertThat(byEmail.provider()).isEqualTo("email");
        assertThat(byGoogle.provider()).isEqualTo("google");
    }

    // ---- Helpers ---------------------------------------------------------------------------------------------------

    /** Runs both calls at the same moment; true for each call that returned, false for each that threw. */
    private static List<Boolean> atTheSameTime(Callable<?> first, Callable<?> second) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (Callable<?> call : List.of(first, second)) {
                futures.add(pool.submit(() -> {
                    start.await();
                    try {
                        call.call();
                        return true;
                    } catch (Exception e) {
                        return false;
                    }
                }));
            }
            start.countDown();
            List<Boolean> results = new ArrayList<>();
            for (Future<Boolean> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private static void assertAbout(Instant actual, Instant from, Duration expected) {
        long seconds = Duration.between(from, actual).toSeconds();
        assertThat(seconds).isBetween(expected.toSeconds() - TOLERANCE_SECONDS, expected.toSeconds() + TOLERANCE_SECONDS);
    }

    /** Reads a time from the JSON, whether it is written as ISO text or as epoch seconds. */
    private static Instant instantAt(String json, String path) {
        Object value = JsonPath.read(json, path);
        if (value instanceof Number number) {
            double seconds = number.doubleValue();
            return Instant.ofEpochSecond((long) seconds);
        }
        return Instant.parse(value.toString());
    }

    private String signUp() throws Exception {
        String email = newEmail();
        register(ticketFor(email, "REGISTER", "OWNER"), "Test Person", PASSWORD).andExpect(status().isOk());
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
        return postJson("/api/auth/otp/request",
                "{\"email\":\"" + email + "\",\"purpose\":\"" + purpose + "\",\"role\":\"" + role + "\"}");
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

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    @TestConfiguration
    static class InboxConfig {

        @Bean
        @Primary
        Inbox bugTypesInbox() {
            return new Inbox();
        }
    }

    /** Test stub for the email sender: keeps the latest code per address and counts the emails sent to it. */
    static class Inbox implements EmailSender {

        private final Map<String, String> latest = new ConcurrentHashMap<>();
        private final Map<String, AtomicInteger> counts = new ConcurrentHashMap<>();

        @Override
        public void sendOtp(OtpEmail email) {
            latest.put(email.to(), email.code());
            counts.computeIfAbsent(email.to(), to -> new AtomicInteger()).incrementAndGet();
        }

        String codeFor(String email) {
            return latest.get(email);
        }

        int sentTo(String email) {
            AtomicInteger count = counts.get(email);
            return count == null ? 0 : count.intValue();
        }
    }
}
