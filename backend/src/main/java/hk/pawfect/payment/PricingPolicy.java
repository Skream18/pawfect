package hk.pawfect.payment;

import hk.pawfect.shared.Money;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/** The owner pays the stay subtotal plus the service fee; the sitter's payout is the subtotal. */
@ConfigurationProperties("pawfect.pricing")
public record PricingPolicy(BigDecimal serviceFeeRate) {

    public PricingPolicy {
        if (serviceFeeRate == null || serviceFeeRate.signum() < 0 || serviceFeeRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("serviceFeeRate must be between 0 and 1");
        }
    }

    public Money serviceFeeOn(Money subtotal) {
        return subtotal.times(serviceFeeRate);
    }
}
