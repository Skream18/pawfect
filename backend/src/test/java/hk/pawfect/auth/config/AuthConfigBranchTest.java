package hk.pawfect.auth.config;

import hk.pawfect.auth.AuthTestProperties;
import org.junit.jupiter.api.Test;
import hk.pawfect.auth.jwt.JwtClaims;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Google settings, the bcrypt strength guard and the JWT claim rules. */
class AuthConfigBranchTest {

    final AuthProperties properties = AuthTestProperties.builder().build();
    final AuthKeys keys = new AuthKeys(properties);
    final JwtConfig jwt = new JwtConfig();

    @Test
    void googleIsEnabledOnlyWithBothAClientIdAndASecret() {
        assertThat(google("id", "secret").enabled()).isTrue();
        assertThat(google("", "secret").enabled()).isFalse();
        assertThat(google("id", "").enabled()).isFalse();
        assertThat(google(" ", "secret").enabled()).isFalse();
        assertThat(google("id", " ").enabled()).isFalse();
        assertThat(google(null, "secret").enabled()).isFalse();
        assertThat(google("id", null).enabled()).isFalse();
    }

    @Test
    void bcryptStrengthMustBeBetweenTenAndSixteen() {
        PasswordConfig config = new PasswordConfig();

        assertThatThrownBy(() -> config.pawfectPasswordEncoder(AuthTestProperties.builder().bcryptStrength(9).build()))
                .hasMessageContaining("between 10 and 16");
        assertThatThrownBy(() -> config.pawfectPasswordEncoder(AuthTestProperties.builder().bcryptStrength(17).build()))
                .hasMessageContaining("between 10 and 16");
        PasswordEncoder low = config.pawfectPasswordEncoder(AuthTestProperties.builder().bcryptStrength(10).build());
        assertThat(low.matches("secret-pass", low.encode("secret-pass"))).isTrue();
        assertThat(config.pawfectPasswordEncoder(AuthTestProperties.builder().bcryptStrength(16).build())).isNotNull();
    }

    @Test
    void aWellFormedTokenIsAccepted() {
        assertThat(decode(token("ivy", "SITTER", List.of("pawfect-app"), "pawfect")).getSubject()).isEqualTo("ivy");
    }

    @Test
    void aTokenWithAWrongAudienceSubjectRoleOrIssuerIsRejected() {
        assertThatThrownBy(() -> decode(token("ivy", "SITTER", List.of("someone-else"), "pawfect")))
                .isInstanceOf(BadJwtException.class);
        assertThatThrownBy(() -> decode(token("ivy", "SITTER", List.of("pawfect-app"), "other-issuer")))
                .isInstanceOf(BadJwtException.class);
        assertThatThrownBy(() -> decode(token("ivy", "WIZARD", List.of("pawfect-app"), "pawfect")))
                .isInstanceOf(BadJwtException.class);
        assertThatThrownBy(() -> decode(token(" ", "SITTER", List.of("pawfect-app"), "pawfect")))
                .isInstanceOf(BadJwtException.class);
    }

    @Test
    void theRoleClaimBecomesAnAuthorityAndNoRoleMeansNone() {
        JwtAuthenticationConverter converter = jwt.pawfectJwtAuthenticationConverter();

        var withRole = converter.convert(Jwt.withTokenValue("t").header("alg", "HS256").subject("ivy")
                .claim(JwtClaims.ROLE, "SITTER").build());
        var withoutRole = converter.convert(Jwt.withTokenValue("t").header("alg", "HS256").subject("ivy").build());

        assertThat(withRole.getAuthorities()).extracting(a -> a.getAuthority()).contains("ROLE_SITTER");
        assertThat(withRole.getName()).isEqualTo("ivy");
        assertThat(withoutRole.getAuthorities()).extracting(a -> a.getAuthority()).noneMatch(a -> a.startsWith("ROLE_"));
    }

    // ---- helpers ------------------------------------------------------------------------------------------

    private Jwt decode(String token) {
        JwtDecoder decoder = jwt.pawfectJwtDecoder(keys, properties);
        return decoder.decode(token);
    }

    private String token(String subject, String role, List<String> audience, String issuer) {
        JwtEncoder encoder = jwt.pawfectJwtEncoder(keys);
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(subject)
                .audience(audience)
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(5)))
                .claim(JwtClaims.ROLE, role)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static AuthProperties.Google google(String id, String secret) {
        return new AuthProperties.Google(id, secret, "{baseUrl}/cb", Duration.ofMinutes(5), true);
    }
}
