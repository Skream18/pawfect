package hk.pawfect.messaging.notification.state;

import hk.pawfect.messaging.notification.DeliveryStatus;

// Not tried yet.
public class PendingState implements IDeliveryState {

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
        return DeliveryStatus.PENDING;
    }

    @Override
    public int getRetryCount() {
        return 0;
    }

    @Override
    public IDeliveryState retry() {
        throw new IllegalStateException("Nothing to retry: the first attempt has not been made");
    }

    @Override
    public IDeliveryState transition(boolean attemptSucceeded) {
        return attemptSucceeded ? new DeliveredState() : new FailedState(0);
    }
}