package hk.pawfect.messaging.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import hk.pawfect.messaging.notification.channel.IChannel;
import hk.pawfect.messaging.notification.persistence.MessageNotification;
import hk.pawfect.messaging.notification.persistence.Notification;
import hk.pawfect.messaging.notification.persistence.NotificationRepository;
import hk.pawfect.messaging.notification.state.DeliveryStates;
import hk.pawfect.messaging.persistence.TextMessage;

@SpringBootTest
@ActiveProfiles("test")
class NotificationServiceTest {

    @Autowired
    private NotificationService notifications;

    @Autowired 
    private NotificationRepository repository;

    // A message object is enough here: the notification service never looks at the booking.
    private static TextMessage message(String from, String to, String text) {
        return new TextMessage(UUID.randomUUID().toString(), "b1", "c1", from, to, text, Instant.now());
    }

    // TC-MSG-37: the receiver gets one MessageNotification that points at the message and shows a preview.
    @Test
    void receiverGetsAMessageNotification() {
        String receiver = "wing-" + UUID.randomUUID();
        TextMessage message = message("mei", receiver, "Hello Wing");

        notifications.onMessageReceived(message);

        List<Notification> received = notifications.notificationsFor(receiver);
        assertEquals(1, received.size());
        MessageNotification notification = assertInstanceOf(MessageNotification.class, received.get(0));
        assertEquals(message.getId(), notification.getMessageId());
        assertEquals("Hello Wing", notification.getPreview());
        assertEquals(DeliveryStatus.DELIVERED, notification.getDeliveryStatus());
    }

    // TC-MSG-38: the sender is not notified about their own message.
    @Test
    void senderGetsNoNotification() {
        String sender = "mei-" + UUID.randomUUID();

        notifications.onMessageReceived(message(sender, "wing-" + UUID.randomUUID(), "Hi"));

        assertTrue(notifications.notificationsFor(sender).isEmpty());
    }

    // TC-MSG-58: a failed delivery and its retry count are saved and read back from the database.
    @Test
    void failedDeliveryIsSavedWithItsRetryCount() {
        MessageNotification notification = new MessageNotification(
                UUID.randomUUID().toString(), message("mei", "wing-" + UUID.randomUUID(), "Hi"), Instant.now());
        notification.setChannels(List.of(new IChannel() {
            @Override
            public void send(Notification n) {
                throw new IllegalStateException("down");
            }

            @Override
            public boolean isAvailable() {
                return true;
            }
        }));
        notification.dispatch();
        repository.save(notification);

        Notification loaded = repository.findById(notification.getNotificationId()).orElseThrow();

        assertEquals(DeliveryStatus.FAILED, loaded.getDeliveryStatus());
        assertEquals(DeliveryStates.MAX_RETRIES, loaded.getRetryCount());
    }
}