package hk.pawfect.messaging.notification.channel;

import org.springframework.stereotype.Component;

import hk.pawfect.messaging.notification.persistence.Notification;

// In-app delivery. The stored Notification row is the in-app notification (the user's notification list reads it)
@Component
public class InAppChannel implements IChannel {

    @Override
    public void send(Notification notification) {
        // Nothing to do: see the class comment.
    }

    @Override
    public boolean isAvailable() {
        return true;
    }
}