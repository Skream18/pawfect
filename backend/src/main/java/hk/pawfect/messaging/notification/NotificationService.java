package hk.pawfect.messaging.notification;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import hk.pawfect.messaging.notification.channel.IChannel;
import hk.pawfect.messaging.notification.persistence.MessageNotification;
import hk.pawfect.messaging.notification.persistence.Notification;
import hk.pawfect.messaging.notification.persistence.NotificationRepository;
import hk.pawfect.messaging.persistence.Message;

// The NotificationService of the UML. The send command calls onMessageReceived after a message is stored
// (sequence diagram, message 6).
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    // The app clock (same DemoClock bean as everywhere else), so "Skip 24 hours" affects notifications too.
    private final Clock clock;

    private final List<IChannel> channels;

    public NotificationService(NotificationRepository notifications, Clock clock, List<IChannel> channels) {
        this.notifications = notifications;
        this.clock = clock;
        this.channels = channels;
    }

    // Creates a MessageNotification for the message's receiver and dispatches it.
    @Transactional
    public void onMessageReceived(Message message) {
        if (message.getReceiverId() == null) {
            return;
        }
        MessageNotification notification =
                new MessageNotification(UUID.randomUUID().toString(), message, clock.instant());
        notification.setChannels(channels);
        notification.dispatch();
        notifications.save(notification); // refactor for saving notification
    }

    // A user's notifications, newest first.
    public List<Notification> notificationsFor(String userId) {
        return notifications.findByRecipientIdOrderBySentAtDesc(userId);
    }
}