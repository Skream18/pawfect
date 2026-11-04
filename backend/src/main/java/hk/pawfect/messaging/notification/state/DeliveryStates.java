package hk.pawfect.messaging.notification.state;

import hk.pawfect.messaging.notification.DeliveryStatus;

// Builds the state object for a stored status. Only the status and the retry count are saved in the database.
public final class DeliveryStates {

    // How many times a failed delivery is retried after the first attempt.
    public static final int MAX_RETRIES = 3;

    private DeliveryStates() {
    }

    public static IDeliveryState of(DeliveryStatus status, int retryCount) {
        return switch (status) {
            case PENDING -> new PendingState();
            case DELIVERED -> new DeliveredState();
            case FAILED -> new FailedState(retryCount);
            case RETRYING -> new RetryingState(retryCount, MAX_RETRIES);
        };
    }
}