package hk.pawfect.payment;

import java.util.Set;

public enum TransactionStatus {
    PENDING,
    PROCESSING,
    SUCCEEDED,
    FAILED;

    public boolean canMoveTo(TransactionStatus next) {
        return switch (this) {
            case PENDING -> Set.of(PROCESSING, FAILED).contains(next);
            case PROCESSING -> Set.of(SUCCEEDED, FAILED).contains(next);
            case SUCCEEDED, FAILED -> false;
        };
    }

    public boolean inFlight() {
        return this == PENDING || this == PROCESSING;
    }
}
