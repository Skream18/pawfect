package hk.pawfect.messaging.command;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import hk.pawfect.messaging.MessageService;
import hk.pawfect.messaging.notification.NotificationService;
import hk.pawfect.messaging.persistence.TextMessage;
import hk.pawfect.shared.Actor;

public class CmdSendTextMessage implements Command<TextMessage> {

    private static final Logger log = LoggerFactory.getLogger(CmdSendTextMessage.class);

    private final MessageService receiver;
    private final NotificationService notifications;
    private final Actor sender;
    private final String bookingId;
    private final String text;
    private final Instant now;

    public CmdSendTextMessage(MessageService receiver, NotificationService notifications, Actor sender,
                              String bookingId, String text, Instant now) {
        this.receiver = receiver;
        this.notifications = notifications;
        this.sender = sender;
        this.bookingId = bookingId;
        this.text = text;
        this.now = now;
    }

    @Override
    public TextMessage execute() {
        // 1. Save the message (permission checks, validation, conversation and receiver are all inside sendText).
        TextMessage saved = receiver.sendText(sender, bookingId, text, now);

        // 2. Notify the receiver (sequence diagram: Command -> NotificationService.onMessageReceived).
        // The message is already saved at this point, so a notification problem must not fail the send.
        try {
            notifications.onMessageReceived(saved);
        } catch (RuntimeException e) {
            log.warn("Message {} was saved but its notification failed", saved.getId(), e);
        }
        return saved;
    }
}