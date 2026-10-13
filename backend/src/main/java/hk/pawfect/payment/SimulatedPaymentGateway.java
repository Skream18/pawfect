package hk.pawfect.payment;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/** Stand-in until a real provider is integrated (§3.6): every transaction succeeds straight away. */
@Component
public class SimulatedPaymentGateway implements PaymentGateway {

    @Override
    public void settle(List<Transaction> transactions, Instant now) {
        for (Transaction t : transactions) {
            if (t.status() == TransactionStatus.PENDING) t.startProcessing(now);
            if (t.status() == TransactionStatus.PROCESSING) t.succeed(now);
        }
    }
}
