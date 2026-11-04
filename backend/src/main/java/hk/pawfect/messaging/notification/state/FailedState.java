package hk.pawfect.messaging.notification.state;

import hk.pawfect.messaging.notification.DeliveryStatus;

// The last attempt failed. retryCount is how many retries have been made so far.
public class FailedState implements IDeliveryState {

    private final int retryCount;

    public FailedState(int retryCount) {
        this.retryCount = retryCount;
    }

    @Override
    public boolean canRetry() {
        return retryCount < DeliveryStates.MAX_RETRIES;
    }

    // With no retries left, a failed notification stays failed.
    @Override
    public boolean isTerminal() {
        return !canRetry();
    }

    @Override
    public DeliveryStatus getStatus() {
        return DeliveryStatus.FAILED;
    }

    @Override
    public int getRetryCount() {
        return retryCount;
    }

    @Override
    public IDeliveryState retry() {
        if (!canRetry()) {
            throw new IllegalStateException("No retries left");
        }
        return new RetryingState(retryCount + 1, DeliveryStates.MAX_RETRIES);
    }

    @Override
    public IDeliveryState transition(boolean attemptSucceeded) {
        throw new IllegalStateException("No attempt is in progress");
    }
}