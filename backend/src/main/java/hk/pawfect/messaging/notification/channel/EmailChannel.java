package hk.pawfect.messaging.notification.channel;

import org.springframework.stereotype.Component;

import hk.pawfect.messaging.notification.persistence.Notification;

// Email delivery. STUB: no mail server is configured, so this channel reports itself unavailable and is skipped.
// It exists so the Strategy structure from the UML is in place. A real version would send mail here.
@Component
public class EmailChannel implements IChannel {

    @Override
    public void send(Notification notification) {
        throw new IllegalStateException("Email is not configured yet");
    }

    @Override
    public boolean isAvailable() {
        return false;
    }
}