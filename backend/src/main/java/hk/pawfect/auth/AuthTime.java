package hk.pawfect.auth;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Wall-clock time for security decisions (token expiry, code expiry, rate limits).
 *
 * <p>Deliberately not the application's {@code DemoClock}: skipping the demo clock forward must never expire
 * real sign-in tokens or codes. It is also deliberately not a {@link Clock} bean, because existing components
 * inject {@code Clock} by type and a second one would make that injection ambiguous.
 */
@Component
public class AuthTime {

    private final Clock clock = Clock.systemUTC();

    public Instant now() {
        return clock.instant();
    }
}
