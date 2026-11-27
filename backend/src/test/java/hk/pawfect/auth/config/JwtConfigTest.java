package hk.pawfect.auth.config;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;

import hk.pawfect.auth.AuthTestProperties;

/** The token checks (decoder) and how a token's role becomes a Spring authority (converter), without Spring. */
class JwtConfigTest {

    private final JwtConfig config = new JwtConfig();
    private final AuthKeys keys = new AuthKeys(AuthTestProperties.defaults());
    private final JwtEncoder encoder = config.pawfectJwtEncoder(keys);
    private final JwtDecoder decoder = config.pawfectJwtDecoder(keys, AuthTestProperties.defaults());

    @Test
    void acceptsAWellFormedToken() {
        Jwt jwt = decoder.decode(sign(claims().subject("usr_1").claim("role", "OWNER").build()));

        assertThat(jwt.getSubject()).isEqualTo("usr_1");
    }

    @Test
    void refusesATokenWithoutASubject() {
        String token = sign(claims().claim("role", "OWNER").build());

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void refusesATokenWithABlankSubject() {
        String token = sign(claims().subject(" ").claim("role", "OWNER").build());

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void refusesATokenWithoutARole() {
        String token = sign(claims().subject("usr_1").build());

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void refusesATokenWithAnUnknownRole() {
        String token = sign(claims().subject("usr_1").claim("role", "SUPERUSER").build());

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void refusesATokenWithoutAnAudience() {
        Instant now = Instant.now();
        String token = sign(JwtClaimsSet.builder()
                .issuer("pawfect")
                .subject("usr_1")
                .claim("role", "OWNER")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .build());

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void refusesATokenForAnotherApp() {
        String token = sign(claims().audience(List.of("some-other-app")).subject("usr_1").claim("role", "OWNER").build());

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    /**
     * Condition coverage (predicate testing) of the three claim checks the decoder runs: each condition of each
     * {@code x != null && ...} check is made true and false at least once, by calling the checks directly.
     */
    @Test
    void eachClaimCheckIsTrueAndFalseForEveryCondition() {
        Map<String, Predicate<Object>> checks = claimChecks(decoder);

        Predicate<Object> audience = checks.get("aud");
        assertThat(audience.test(null)).isFalse();
        assertThat(audience.test(List.of("some-other-app"))).isFalse();
        assertThat(audience.test(List.of("pawfect-app"))).isTrue();

        Predicate<Object> subject = checks.get("sub");
        assertThat(subject.test(null)).isFalse();
        assertThat(subject.test("  ")).isFalse();
        assertThat(subject.test("usr_1")).isTrue();

        Predicate<Object> role = checks.get("role");
        assertThat(role.test(null)).isFalse();
        assertThat(role.test("SUPERUSER")).isFalse();
        assertThat(role.test("OWNER")).isTrue();
    }

    @Test
    void turnsTheRoleIntoAnAuthorityAndTheSubjectIntoTheName() {
        AbstractAuthenticationToken authentication = config.pawfectJwtAuthenticationConverter()
                .convert(jwt("usr_1", "SITTER"));

        assertThat(authentication.getName()).isEqualTo("usr_1");
        // Spring Security 7 also adds FACTOR_BEARER ("signed in with a token"); only the ROLE_ ones come from the claim.
        assertThat(roles(authentication)).containsExactly("ROLE_SITTER");
    }

    @Test
    void aTokenWithoutARoleGetsNoAuthority() {
        AbstractAuthenticationToken authentication = config.pawfectJwtAuthenticationConverter()
                .convert(jwt("usr_1", null));

        assertThat(roles(authentication)).isEmpty();
    }

    /** The claim checks inside the decoder, by claim name, read with reflection because Spring keeps them private. */
    @SuppressWarnings("unchecked")
    private static Map<String, Predicate<Object>> claimChecks(JwtDecoder decoder) {
        Object all = fieldOfType(decoder, OAuth2TokenValidator.class);
        Map<String, Predicate<Object>> checks = new HashMap<>();
        for (Object validator : (Collection<?>) fieldOfType(all, Collection.class)) {
            if (validator instanceof JwtClaimValidator<?>) {
                checks.put((String) fieldOfType(validator, String.class), (Predicate<Object>) fieldOfType(validator, Predicate.class));
            }
        }
        assertThat(checks).containsKeys("aud", "sub", "role");
        return checks;
    }

    private static Object fieldOfType(Object target, Class<?> type) {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && type.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    try {
                        Object value = field.get(target);
                        if (value != null) return value;
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                }
            }
        }
        throw new IllegalStateException("No " + type.getSimpleName() + " field in " + target.getClass().getName());
    }

    private static List<String> roles(AbstractAuthenticationToken authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .toList();
    }

    private static JwtClaimsSet.Builder claims() {
        Instant now = Instant.now();
        return JwtClaimsSet.builder()
                .issuer("pawfect")
                .audience(List.of("pawfect-app"))
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(now.plusSeconds(600));
    }

    private String sign(JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static Jwt jwt(String subject, String role) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60));
        if (role != null) builder.claim("role", role);
        return builder.build();
    }
}