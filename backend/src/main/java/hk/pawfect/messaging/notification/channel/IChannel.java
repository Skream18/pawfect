package hk.pawfect.messaging.notification.channel;

import hk.pawfect.messaging.notification.persistence.Notification;

// Strategy interface: one way of delivering a notification (in-app, email, ...). Channels are interchangeable
public interface IChannel {

    // Delivers the notification. Throws a RuntimeException if delivery fails.
    void send(Notification notification);

    // False if this channel cannot be used right now, in which case it is skipped.
    boolean isAvailable();
}