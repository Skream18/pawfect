package hk.pawfect.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import hk.pawfect.account.Account;
import hk.pawfect.account.AccountRepository;
import hk.pawfect.account.LoggingMailSender;
import hk.pawfect.account.PasswordResetService;
import hk.pawfect.config.DemoClock;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PasswordResetControllerTest {

    private static final Pattern CODE = Pattern.compile("\\b(\\d{6})\\b");
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private LoggingMailSender mail;

    @Autowired
    private DemoClock clock;

    @AfterEach
    void reset() {
        clock.setOffsetMs(0);
        mail.clear();
    }

    @Test
    void anUnknownEmailLooksTheSameAsAKnownOne() throws Exception {
        mvc.perform(post("/api/auth/password-reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("email", "nobody-" + UUID.randomUUID() + "@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(PasswordResetService.REQUESTED));
        assertThat(mail.all()).isEmpty();
    }

    @Test
    void aWrongCodeIsRejectedWithTheUseCaseMessage() throws Exception {
        String email = account();
        request(email);

        String wrong = code(email).equals("000000") ? "000001" : "000000";
        mvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of(
                                "email", email, "code", wrong, "newPassword", "new-password"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(PasswordResetService.INVALID_CODE));
    }

    @Test
    void confirmingStoresAHashOfTheNewPassword() throws Exception {
        String email = account();
        request(email);
        String code = code(email);

        mvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of(
                                "email", email, "code", code, "newPassword", "new-password"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(PasswordResetService.UPDATED));

        Account account = accounts.findByEmail(email).orElseThrow();
        assertThat(passwords.matches("new-password", account.passwordHash())).isTrue();
        assertThat(account.passwordHash()).doesNotContain("new-password");
    }

    @Test
    void anExpiredCodeIsNotTheSameErrorAsAWrongOne() throws Exception {
        String email = account();
        request(email);
        clock.setOffsetMs(Duration.ofMinutes(11).toMillis());

        mvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of(
                                "email", email, "code", code(email), "newPassword", "new-password"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(PasswordResetService.EXPIRED));
    }

    private String account() {
        String id = "reset-" + UUID.randomUUID();
        String email = id + "@example.com";
        accounts.save(Account.activated(id, email, "Reset Tester", Role.OWNER, passwords.encode("old-password")));
        return email;
    }

    private void request(String email) throws Exception {
        mvc.perform(post("/api/auth/password-reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(PasswordResetService.REQUESTED));
    }

    private String code(String email) {
        String body = mail.latestTo(email).orElseThrow().body();
        Matcher matcher = CODE.matcher(body);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }
}
