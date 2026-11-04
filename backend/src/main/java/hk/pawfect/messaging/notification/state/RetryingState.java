package hk.pawfect.messaging.notification.state;

import hk.pawfect.messaging.notification.DeliveryStatus;

// A retry is in progress. retryCount counts this retry.
public class RetryingState implements IDeliveryState {

    private final int retryCount;
    private final int maxRetries;

    public RetryingState(int retryCount, int maxRetries) {
        this.retryCount = retryCount;
        this.maxRetries = maxRetries;
    }

    // One retry at a time: a new one can only start after this one has finished.
    @Override
    public boolean canRetry() {
        return false;
    }

    @Override
    public boolean isTerminal() {
        return false;
    }

    @Override
    public DeliveryStatus getStatus() {
        return DeliveryStatus.RETRYING;
    }

    @Override
    public int getRetryCount() {
        return retryCount;
    }

    @Override
    public IDeliveryState retry() {
        throw new IllegalStateException("A retry is already in progress (" + retryCount + " of " + maxRetries + ")");
    }

    @Override
    public IDeliveryState transition(boolean attemptSucceeded) {
        return attemptSucceeded ? new DeliveredState() : new FailedState(retryCount);
    }
}