package hk.pawfect.auth;

import com.jayway.jsonpath.JsonPath;
import hk.pawfect.auth.mail.EmailDeliveryException;
import hk.pawfect.auth.mail.EmailSender;
import hk.pawfect.auth.mail.OtpEmail;
import hk.pawfect.auth.otp.OtpCleanupJob;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The time limits: a code lasts 10 minutes, a ticket 30 minutes, a lock 15 minutes, at most 5 codes an hour, and old
 * codes are deleted after 24 hours. Instead of waiting, the test moves the module's clock ({@link MovableClock})
 * forward. Also checks that a failed email leaves no usable code behind.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pawfect-time;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthTimeLimitsTest {

    private static final String PASSWORD = "correct-horse-1";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private MovableClock clock;

    @Autowired
    private Inbox inbox;

    @Autowired
    private OtpCleanupJob cleanupJob;

    @BeforeEach
    void startAtTheRealTime() {
        clock.reset();
        inbox.failNext = false;
    }

    @AfterEach
    void putTheClockBack() {
        clock.reset();
        inbox.failNext = false;
    }

    @Test
    void aCodeStopsWorkingAfterTenMinutes() throws Exception {
        String email = newEmail();
        requestCode(email, "REGISTER", "OWNER").andExpect(status().isAccepted());

        clock.advance(Duration.ofMinutes(10).plusSeconds(1));

        verify(email, "REGISTER", inbox.codeFor(email))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CODE_EXPIRED"));
        // The expired code was closed and saved, so it is gone for good.
        verify(email, "REGISTER", inbox.codeFor(email))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NO_CODE"));
    }

    @Test
    void aCodeStillWorksJustBeforeTenMinutes() throws Exception {
        String email = newEmail();
        requestCode(email, "REGISTER", "OWNER").andExpect(status().isAccepted());

        clock.advance(Duration.ofMinutes(9).plusSeconds(50));

        verify(email, "REGISTER", inbox.codeFor(email)).andExpect(status().isOk());
    }

    @Test
    void aTicketMustBeUsedWithinThirtyMinutes() throws Exception {
        String email = newEmail();
        String ticket = ticketFor(email, "REGISTER", "OWNER");

        clock.advance(Duration.ofMinutes(31));

        register(ticket, "Mei", PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_TICKET"));
    }

    @Test
    void aLockedAccountOpensAgainAfterFifteenMinutes() throws Exception {
        String email = newEmail();
        register(ticketFor(email, "REGISTER", "SITTER"), "Mei", PASSWORD).andExpect(status().isOk());
        for (int i = 0; i < 5; i++) {
            login(email, "wrong-password").andExpect(status().isUnauthorized());
        }
        login(email, PASSWORD).andExpect(status().isTooManyRequests());

        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        login(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void atMostFiveCodesAnHourPerEmail() throws Exception {
        String email = newEmail();
        for (int i = 0; i < 5; i++) {
            requestCode(email, "REGISTER", "OWNER").andExpect(status().isAccepted());
            clock.advance(Duration.ofSeconds(31));
        }

        requestCode(email, "REGISTER", "OWNER")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "3600"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_CODES"));
        // Each new code replaced the one before; the latest still works.
        verify(email, "REGISTER", inbox.codeFor(email)).andExpect(status().isOk());
    }

    @Test
    void aFailedEmailLeavesNoCodeBehind() throws Exception {
        String email = newEmail();
        inbox.failNext = true;

        requestCode(email, "REGISTER", "OWNER")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("EMAIL_DELIVERY_FAILED"));

        // The failed code was rolled back, so there is no 30-second wait before trying again.
        requestCode(email, "REGISTER", "OWNER").andExpect(status().isAccepted());
        verify(email, "REGISTER", inbox.codeFor(email)).andExpect(status().isOk());
    }

    @Test
    void theHourlyCleanupDeletesCodesOlderThanADay() throws Exception {
        String email = newEmail();
        requestCode(email, "REGISTER", "OWNER").andExpect(status().isAccepted());

        clock.advance(Duration.ofHours(25));
        cleanupJob.run();
        // A second run finds nothing left to delete.
        cleanupJob.run();

        verify(email, "REGISTER", inbox.codeFor(email))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NO_CODE"));
    }

    // ---- Helpers ---------------------------------------------------------------------------------------------------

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
    static class TestDoubles {

        @Bean
        @Primary
        MovableClock movableClock() {
            return new MovableClock();
        }

        @Bean
        @Primary
        Inbox timeLimitsInbox() {
            return new Inbox();
        }
    }

    /** The module's clock, which the test can move forward instead of waiting. */
    static class MovableClock extends AuthTime {

        private volatile Duration offset = Duration.ZERO;

        @Override
        public Instant now() {
            return super.now().plus(offset);
        }

        void advance(Duration by) {
            offset = offset.plus(by);
        }

        void reset() {
            offset = Duration.ZERO;
        }
    }

    /** Keeps the latest code per address instead of sending it; can be told to fail like SendGrid being down. */
    static class Inbox implements EmailSender {

        private final Map<String, String> latest = new ConcurrentHashMap<>();
        volatile boolean failNext;

        @Override
        public void sendOtp(OtpEmail email) {
            if (failNext) {
                failNext = false;
                throw new EmailDeliveryException("SendGrid HTTP 503", null);
            }
            latest.put(email.to(), email.code());
        }

        String codeFor(String email) {
            return latest.get(email);
        }
    }
}
