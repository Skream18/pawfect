package hk.pawfect.booking;

import hk.pawfect.shared.Money;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Stand-in for a sitter-profile backend, which doesn't exist yet: just enough to price a booking request.
 * Delete this once sitter profiles (rates included) are served from a real backend.
 */
@Component
public class SitterRateLookup {

    private static final Money DEFAULT_RATE = Money.hkd(20_000);

    private static final Map<String, Money> RATES = Map.of(
            "wing", Money.hkd(22_000),
            "daniel", Money.hkd(18_000));

    public Money rateFor(String sitterId) {
        return RATES.getOrDefault(sitterId, DEFAULT_RATE);
    }
}
