package hk.pawfect.messaging.notification.state;

import hk.pawfect.messaging.notification.DeliveryStatus;

// Delivered. Final.
public class DeliveredState implements IDeliveryState {

    @Override
    public boolean canRetry() {
        return false;
    }

    @Override
    public boolean isTerminal() {
        return true;
    }

    @Override
    public DeliveryStatus getStatus() {
        return DeliveryStatus.DELIVERED;
    }

    @Override
    public int getRetryCount() {
        return 0;
    }

    @Override
    public IDeliveryState retry() {
        throw new IllegalStateException("Already delivered");
    }

    @Override
    public IDeliveryState transition(boolean attemptSucceeded) {
        throw new IllegalStateException("Already delivered");
    }
}