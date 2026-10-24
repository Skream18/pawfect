package hk.pawfect.auth.jwt;

import hk.pawfect.auth.AuthTime;
import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.auth.user.UserAccount;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Issues signed access tokens carrying the user id ({@code sub}) and role. */
@Service
public class JwtTokenService {

    private final JwtEncoder encoder;
    private final AuthProperties.Jwt settings;
    private final AuthTime time;

    public JwtTokenService(JwtEncoder encoder, AuthProperties properties, AuthTime time) {
        this.encoder = encoder;
        this.settings = properties.jwt();
        this.time = time;
    }

    public IssuedToken issue(UserAccount user) {
        Instant now = time.now();
        Duration ttl = settings.accessTokenTtl();
        Instant expiresAt = now.plus(ttl);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(settings.issuer())
                .audience(List.of(settings.audience()))
                .subject(user.getId())
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(expiresAt)
                .claim(JwtClaims.ROLE, user.getRole().name())
                .claim(JwtClaims.EMAIL, user.getEmail())
                .claim(JwtClaims.NAME, user.getDisplayName())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, expiresAt, ttl.toSeconds());
    }

    public record IssuedToken(String value, Instant expiresAt, long expiresInSeconds) {
    }
}
