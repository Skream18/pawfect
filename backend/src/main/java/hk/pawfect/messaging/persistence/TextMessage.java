package hk.pawfect.messaging.persistence;

import java.time.Instant;

import hk.pawfect.messaging.MessageKind;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

// A plain text message (the "TextMessage" class in the UML). "TEXT" is stored in the kind column.
@Entity
@DiscriminatorValue("TEXT")
public class TextMessage extends Message {  // extend abstract class Message

    // The UML calls this "content". The column keeps its Cycle 1 name, "text".
    @Column(name = "text", length = 2000)
    private String content;

    protected TextMessage() {
    }

    public TextMessage(String id, String bookingId, String conversationId, String fromUserId,
                       String receiverId, String content, Instant sentAt) {
        super(id, bookingId, conversationId, fromUserId, receiverId, sentAt);
        this.content = content;
    }

    @Override
    public MessageKind getKind() {
        return MessageKind.TEXT;
    }

    @Override
    public String getText() {
        return content;
    }

    public String getContent() {
        return content;
    }
}