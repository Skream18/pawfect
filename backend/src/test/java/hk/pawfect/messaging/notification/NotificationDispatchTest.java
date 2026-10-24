package hk.pawfect.messaging.notification;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import hk.pawfect.messaging.notification.channel.EmailChannel;
import hk.pawfect.messaging.notification.channel.IChannel;
import hk.pawfect.messaging.notification.channel.InAppChannel;
import hk.pawfect.messaging.notification.persistence.MessageNotification;
import hk.pawfect.messaging.notification.persistence.Notification;
import hk.pawfect.messaging.notification.state.DeliveryStates;
import hk.pawfect.messaging.persistence.TextMessage;

class NotificationDispatchTest {

    // A channel we control: it can be unavailable or failing, and it counts how often it was asked to send.
    private static class FakeChannel implements IChannel {
        private final boolean available;
        private final boolean failing;
        int attempts = 0;

        FakeChannel(boolean available, boolean failing) {
            this.available = available;
            this.failing = failing;
        }

        @Override
        public void send(Notification notification) {
            attempts++;
            if (failing) {
                throw new IllegalStateException("channel down");
            }
        }

        @Override
        public boolean isAvailable() {
            return available;
        }
    }

    // A channel that fails its first few attempts and then works.
    private static class FlakyChannel implements IChannel {
        private int failuresLeft;
        int attempts = 0;

        FlakyChannel(int failures) {
            this.failuresLeft = failures;
        }

        @Override
        public void send(Notification notification) {
            attempts++;
            if (failuresLeft > 0) {
                failuresLeft--;
                throw new IllegalStateException("temporary failure");
            }
        }

        @Override
        public boolean isAvailable() {
            return true;
        }
    }

    private static MessageNotification notificationWith(IChannel... channels) {
        TextMessage message = new TextMessage("m1", "b1", "c1", "mei", "wing", "Hello", Instant.now());
        MessageNotification notification = new MessageNotification("n1", message, Instant.now());
        notification.setChannels(List.of(channels));
        return notification;
    }

    // TC-MSG-43: a new notification is PENDING until it is dispatched.
    @Test
    void newNotificationIsPending() {
        assertEquals(DeliveryStatus.PENDING, notificationWith().getDeliveryStatus());
    }

    // TC-MSG-44: one working channel -> DELIVERED, and the channel was asked once.
    @Test
    void workingChannelDeliversTheNotification() {
        FakeChannel channel = new FakeChannel(true, false);
        MessageNotification notification = notificationWith(channel);

        notification.dispatch();

        assertEquals(DeliveryStatus.DELIVERED, notification.getDeliveryStatus());
        assertEquals(1, channel.attempts);
    }

    // TC-MSG-45: an unavailable channel is skipped, and with no other channel the delivery FAILED.
    @Test
    void unavailableChannelIsSkipped() {
        FakeChannel channel = new FakeChannel(false, false);
        MessageNotification notification = notificationWith(channel);

        notification.dispatch();

        assertEquals(0, channel.attempts);
        assertEquals(DeliveryStatus.FAILED, notification.getDeliveryStatus());
    }

    // TC-MSG-46: a channel that throws does not stop the next one, and one success is enough -> DELIVERED.
    @Test
    void failingChannelDoesNotStopTheOthers() {
        FakeChannel failing = new FakeChannel(true, true);
        FakeChannel working = new FakeChannel(true, false);
        MessageNotification notification = notificationWith(failing, working);

        notification.dispatch();

        assertEquals(1, failing.attempts);
        assertEquals(1, working.attempts);
        assertEquals(DeliveryStatus.DELIVERED, notification.getDeliveryStatus());
    }

    // TC-MSG-47: every channel failing -> FAILED.
    @Test
    void allChannelsFailingMeansFailed() {
        MessageNotification notification = notificationWith(new FakeChannel(true, true), new FakeChannel(true, true));

        notification.dispatch();

        assertEquals(DeliveryStatus.FAILED, notification.getDeliveryStatus());
    }

    // TC-MSG-48: the real channels: in-app is available, the email stub is not.
    @Test
    void inAppIsAvailableAndEmailStubIsNot() {
        assertTrue(new InAppChannel().isAvailable());
        assertFalse(new EmailChannel().isAvailable());
    }

    // TC-MSG-55: a channel that always fails gets the first attempt plus 3 retries, then the notification stays FAILED.
    @Test
    void alwaysFailingChannelIsRetriedThenFailsForGood() {
        FakeChannel channel = new FakeChannel(true, true);
        MessageNotification notification = notificationWith(channel);

        notification.dispatch();

        assertEquals(1 + DeliveryStates.MAX_RETRIES, channel.attempts);
        assertEquals(DeliveryStatus.FAILED, notification.getDeliveryStatus());
        assertEquals(DeliveryStates.MAX_RETRIES, notification.getRetryCount());
    }

    // TC-MSG-56: a temporary failure is recovered by retrying: 2 failures then success = 3 attempts, DELIVERED.
    @Test
    void temporaryFailureIsRecoveredByRetrying() {
        FlakyChannel channel = new FlakyChannel(2);
        MessageNotification notification = notificationWith(channel);

        notification.dispatch();

        assertEquals(3, channel.attempts);
        assertEquals(DeliveryStatus.DELIVERED, notification.getDeliveryStatus());
    }

    // TC-MSG-57: a notification can only be dispatched once.
    @Test
    void notificationCanOnlyBeDispatchedOnce() {
        FakeChannel channel = new FakeChannel(true, false);
        MessageNotification notification = notificationWith(channel);
        notification.dispatch();

        assertThrows(IllegalStateException.class, notification::dispatch);
        assertEquals(1, channel.attempts);
    }
}