package hk.pawfect.shared;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** An amount in Hong Kong dollars, held in cents. */
public record Money(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Amount in cents") long amountMinor,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = HKD) String currency) {

    public static final String HKD = "HKD";

    public Money {
        if (!HKD.equals(currency)) throw new IllegalArgumentException("Only HKD is supported");
        if (amountMinor < 0) throw new IllegalArgumentException("Money cannot be negative");
    }

    public static Money hkd(long amountMinor) {
        return new Money(amountMinor, HKD);
    }

    public Money plus(Money other) {
        return hkd(amountMinor + other.amountMinor);
    }

    public Money times(long factor) {
        return hkd(Math.multiplyExact(amountMinor, factor));
    }

    public Money times(BigDecimal rate) {
        return hkd(BigDecimal.valueOf(amountMinor).multiply(rate).setScale(0, RoundingMode.HALF_UP).longValueExact());
    }
}
