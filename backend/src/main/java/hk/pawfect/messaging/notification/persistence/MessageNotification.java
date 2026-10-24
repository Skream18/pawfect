package hk.pawfect.messaging.notification.persistence;

import java.time.Instant;

import hk.pawfect.messaging.persistence.Message;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

// "You have a new message": the notification created when a chat message is stored (the UML's MessageNotification).
@Entity
@DiscriminatorValue("MESSAGE")
public class MessageNotification extends Notification {

    static final int PREVIEW_LENGTH = 80;

    // The UML has message : Message. We keep its id, so no database link between the two modules' tables.
    private String messageId;

    // A short piece of the message text to show in the notification.
    @Column(length = 100)
    private String preview;

    protected MessageNotification() {
    }

    // Sequence diagram: MessageNotification(TextMessage). The recipient is the message's receiver.
    public MessageNotification(String notificationId, Message message, Instant sentAt) {
        super(notificationId, message.getReceiverId(), sentAt);
        this.messageId = message.getId();
        this.preview = previewOf(message.getText());
    }

    // Text up to 80 characters is used as it is. Longer text is cut to 80, ending with "...". Empty text becomes "New message".
    static String previewOf(String text) {
        if (text == null || text.isBlank()) {
            return "New message";
        }
        String trimmed = text.trim();
        if (trimmed.length() <= PREVIEW_LENGTH) {
            return trimmed;
        }
        return trimmed.substring(0, PREVIEW_LENGTH - 3) + "...";
    }

    public String getMessageId() {
        return messageId;
    }

    public String getPreview() {
        return preview;
    }
}