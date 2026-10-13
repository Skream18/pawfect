package hk.pawfect.payment;

import java.time.Instant;
import java.util.List;

/** The payment provider: moves charges, refunds and payouts from in flight to their outcome. */
public interface PaymentGateway {

    void settle(List<Transaction> transactions, Instant now);
}
