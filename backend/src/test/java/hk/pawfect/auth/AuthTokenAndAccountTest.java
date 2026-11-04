package hk.pawfect.auth;

import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountService;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The access token (what it carries, and which tokens are refused), changing the account name, and the account rules
 * behind Google sign-in. Runs against H2 like {@link AuthOtpFlowTest}.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pawfect-accounts;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthTokenAndAccountTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserAccountService users;

    @Autowired
    private JwtTokenService tokens;

    @Autowired
    private JwtEncoder encoder;

    @Autowired
    private JwtDecoder decoder;

    // ---- The token ----------------------------------------------------------------------------------------------

    @Test
    void theTokenCarriesTheUserIdAndRole() {
        UserAccount account = newGoogleUser(Role.SITTER);

        JwtTokenService.IssuedToken issued = tokens.issue(account);
        Jwt jwt = decoder.decode(issued.value());

        assertThat(jwt.getSubject()).isEqualTo(account.getId());
        assertThat(jwt.getClaimAsString("role")).isEqualTo("SITTER");
        assertThat(jwt.getClaimAsString("email")).isEqualTo(account.getEmail());
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("pawfect");
        assertThat(jwt.getAudience()).contains("pawfect-app");
        assertThat(jwt.getId()).isNotBlank();
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(60));
        assertThat(issued.expiresInSeconds()).isEqualTo(3600);
    }

    @Test
    void refusesAnExpiredToken() throws Exception {
        Instant now = Instant.now();
        String token = sign(claims("usr_x", "OWNER", "pawfect-app").issuedAt(now.minusSeconds(7200))
                .notBefore(now.minusSeconds(7200)).expiresAt(now.minusSeconds(3600)).build());

        assertMeRefuses(token);
    }

    @Test
    void refusesATokenMeantForAnotherApp() throws Exception {
        assertMeRefuses(sign(claims("usr_x", "OWNER", "some-other-app").build()));
    }

    @Test
    void refusesATokenWithAnUnknownRole() throws Exception {
        assertMeRefuses(sign(claims("usr_x", "SUPERUSER", "pawfect-app").build()));
    }

    @Test
    void refusesATokenSignedWithAnotherKey() throws Exception {
        byte[] otherKey = new byte[32];
        new SecureRandom().nextBytes(otherKey);
        JwtEncoder forger = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(otherKey, "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256).build();
        String token = forger.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                claims("usr_x", "ADMIN", "pawfect-app").build())).getTokenValue();

        assertMeRefuses(token);
    }

    @Test
    void refusesATokenWhoseRoleWasEdited() throws Exception {
        UserAccount owner = newGoogleUser(Role.OWNER);
        String[] parts = tokens.issue(owner).value().split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                .replace("\"role\":\"OWNER\"", "\"role\":\"ADMIN\"");
        String edited = parts[0] + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + "." + parts[2];

        assertMeRefuses(edited);
    }

    // ---- Changing the name --------------------------------------------------------------------------------------

    @Test
    void renamesTheSignedInAccount() throws Exception {
        String token = tokens.issue(newGoogleUser(Role.OWNER)).value();

        mvc.perform(patch("/api/auth/me").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Mei Chan\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mei Chan"));
        mvc.perform(patch("/api/auth/me").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void renamingNeedsAToken() throws Exception {
        mvc.perform(patch("/api/auth/me").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Mei\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    // ---- Google sign-in: account rules --------------------------------------------------------------------------

    @Test
    void googleCreatesANewAccountWithTheChosenRole() {
        String subject = "g-" + UUID.randomUUID();
        String email = newEmail();

        UserAccount account = users.resolveGoogleUser(subject, email, true, "Ka Ho", Role.SITTER);

        assertThat(account.getRole()).isEqualTo(Role.SITTER);
        assertThat(account.getEmail()).isEqualTo(email);
        assertThat(account.getDisplayName()).isEqualTo("Ka Ho");
        assertThat(account.isEmailVerified()).isTrue();
        assertThat(account.getGoogleSubject()).isEqualTo(subject);
    }

    @Test
    void aReturningGoogleUserKeepsTheirRole() {
        String subject = "g-" + UUID.randomUUID();
        UserAccount first = users.resolveGoogleUser(subject, newEmail(), true, "Mei", Role.OWNER);

        UserAccount again = users.resolveGoogleUser(subject, first.getEmail(), true, "Mei", Role.SITTER);

        assertThat(again.getId()).isEqualTo(first.getId());
        assertThat(again.getRole()).isEqualTo(Role.OWNER);
    }

    @Test
    void googleLinksToAnExistingPasswordAccountWithTheSameEmail() {
        String email = newEmail();
        UserAccount byPassword = users.registerWithPassword(email, Role.OWNER, "Mei", "correct-horse-1");

        UserAccount byGoogle = users.resolveGoogleUser("g-" + UUID.randomUUID(), email, true, "Mei", Role.SITTER);

        assertThat(byGoogle.getId()).isEqualTo(byPassword.getId());
        assertThat(byGoogle.getRole()).isEqualTo(Role.OWNER);
        assertThat(byGoogle.getGoogleSubject()).isNotNull();
    }

    @Test
    void googleCannotTakeOverAnEmailLinkedToAnotherGoogleAccount() {
        String email = newEmail();
        users.resolveGoogleUser("g-" + UUID.randomUUID(), email, true, "Mei", Role.OWNER);

        assertCode(() -> users.resolveGoogleUser("g-" + UUID.randomUUID(), email, true, "Mei", Role.OWNER),
                "GOOGLE_ACCOUNT_MISMATCH");
    }

    @Test
    void googleMustHaveVerifiedTheEmail() {
        assertCode(() -> users.resolveGoogleUser("g-" + UUID.randomUUID(), newEmail(), false, "Mei", Role.OWNER),
                "EMAIL_NOT_VERIFIED");
    }

    @Test
    void aNewGoogleAccountNeedsARole() {
        assertCode(() -> users.resolveGoogleUser("g-" + UUID.randomUUID(), newEmail(), true, "Mei", null),
                "ROLE_REQUIRED");
    }

    @Test
    void googleCannotCreateAnAdmin() {
        assertCode(() -> users.resolveGoogleUser("g-" + UUID.randomUUID(), newEmail(), true, "Sam", Role.ADMIN),
                "ROLE_NOT_ALLOWED");
    }

    // ---- Helpers ------------------------------------------------------------------------------------------------

    private UserAccount newGoogleUser(Role role) {
        return users.resolveGoogleUser("g-" + UUID.randomUUID(), newEmail(), true, "Test Person", role);
    }

    private JwtClaimsSet.Builder claims(String subject, String role, String audience) {
        Instant now = Instant.now();
        return JwtClaimsSet.builder()
                .issuer("pawfect")
                .audience(List.of(audience))
                .subject(subject)
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(now.plusSeconds(600))
                .claim("role", role);
    }

    private String sign(JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private void assertMeRefuses(String token) throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    private static void assertCode(Runnable call, String code) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo(code));
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }
}
