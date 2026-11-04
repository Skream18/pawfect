package hk.pawfect.messaging.notification.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import hk.pawfect.messaging.notification.DeliveryStatus;

class DeliveryStateTest {

    // TC-MSG-49: a first attempt that works ends in DELIVERED, which is final.
    @Test
    void pendingBecomesDeliveredOnSuccess() {
        IDeliveryState next = new PendingState().transition(true);

        assertEquals(DeliveryStatus.DELIVERED, next.getStatus());
        assertTrue(next.isTerminal());
    }

    // TC-MSG-50: a first attempt that fails ends in FAILED, with retries still available.
    @Test
    void pendingBecomesFailedOnFailureAndCanRetry() {
        IDeliveryState next = new PendingState().transition(false);

        assertEquals(DeliveryStatus.FAILED, next.getStatus());
        assertTrue(next.canRetry());
        assertFalse(next.isTerminal());
        assertEquals(0, next.getRetryCount());
    }

    // TC-MSG-51: a retry is RETRYING, and then it either delivers or fails again with the count kept.
    @Test
    void retryingBecomesDeliveredOrFailedAgain() {
        IDeliveryState retrying = new FailedState(0).retry();

        assertEquals(DeliveryStatus.RETRYING, retrying.getStatus());
        assertEquals(1, retrying.getRetryCount());
        assertEquals(DeliveryStatus.DELIVERED, retrying.transition(true).getStatus());

        IDeliveryState failedAgain = retrying.transition(false);
        assertEquals(DeliveryStatus.FAILED, failedAgain.getStatus());
        assertEquals(1, failedAgain.getRetryCount());
    }

    // TC-MSG-52: boundary test: with MAX_RETRIES - 1 retries made one is left, with MAX_RETRIES none is.
    @Test
    void retriesStopAtTheMaximum() {
        assertTrue(new FailedState(DeliveryStates.MAX_RETRIES - 1).canRetry());

        IDeliveryState exhausted = new FailedState(DeliveryStates.MAX_RETRIES);
        assertFalse(exhausted.canRetry());
        assertTrue(exhausted.isTerminal());
        assertThrows(IllegalStateException.class, exhausted::retry);
    }

    // TC-MSG-53: states that are finished, or have no attempt in progress, refuse the wrong moves.
    @Test
    void wrongMovesAreRefused() {
        assertThrows(IllegalStateException.class, () -> new DeliveredState().transition(true));
        assertThrows(IllegalStateException.class, () -> new FailedState(0).transition(true));
        assertThrows(IllegalStateException.class, () -> new PendingState().retry());
    }

    // TC-MSG-54: the factory rebuilds the right state from a stored status and retry count.
    @Test
    void factoryRebuildsTheStateFromStatusAndCount() {
        assertEquals(DeliveryStatus.PENDING, DeliveryStates.of(DeliveryStatus.PENDING, 0).getStatus());
        assertTrue(DeliveryStates.of(DeliveryStatus.FAILED, 2).canRetry());
        assertFalse(DeliveryStates.of(DeliveryStatus.FAILED, DeliveryStates.MAX_RETRIES).canRetry());
        assertEquals(DeliveryStatus.RETRYING, DeliveryStates.of(DeliveryStatus.RETRYING, 1).getStatus());
        assertEquals(DeliveryStatus.DELIVERED, DeliveryStates.of(DeliveryStatus.DELIVERED, 0).getStatus());
    }
}