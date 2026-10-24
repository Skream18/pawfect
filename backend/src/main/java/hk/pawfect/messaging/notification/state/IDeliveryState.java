package hk.pawfect.messaging.notification.state;

import hk.pawfect.messaging.notification.DeliveryStatus;

// State interface: what a notification may do depends on where it is in its delivery.
public interface IDeliveryState {

    // True if a retry may be started from this state.
    boolean canRetry();

    // True if nothing more can happen to the notification.
    boolean isTerminal();

    DeliveryStatus getStatus();

    // How many retries have been made (0 for states that have not retried).
    int getRetryCount();

    // Starts a retry. Only Failed states with retries left allow it.
    IDeliveryState retry();

    // Applies the result of the attempt in progress and returns the next state.
    IDeliveryState transition(boolean attemptSucceeded);
}