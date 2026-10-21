package hk.pawfect.messaging.persistence;

import java.time.Instant;

import hk.pawfect.messaging.MessageKind;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;

@Entity
@Table(name = "chat_messages", indexes = @Index(name = "idx_chat_messages_booking", columnList = "bookingId"))
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "kind", discriminatorType = DiscriminatorType.STRING)
public abstract class Message { // refactored to abstract class

    @Id
    private String id;

    @Column(nullable = false)
    private String bookingId;

    private String conversationId; // refactor: links the message to its Conversation

    // User id of whoever wrote it. Null for SYSTEM messages, which nobody wrote.
    private String fromUserId;

    // needed for Notification
    private String receiverId;

    @Column(nullable = false)
    private Instant sentAt;

    protected Message() {
    }

    // Only the subclasses call this. Message itself can never be created, because it is abstract.
    protected Message(String id, String bookingId, String conversationId, String fromUserId, String receiverId, Instant sentAt) {
        this.id = id;
        this.bookingId = bookingId;
        this.conversationId = conversationId;
        this.fromUserId = fromUserId;
        this.receiverId = receiverId;
        this.sentAt = sentAt;
    }

    // What each subclass must say about itself.
    public abstract MessageKind getKind();

    // The text shown in the chat. For text messages it is the content. Photo/video messages will return a caption or null.
    public abstract String getText();

    public String getId() {
        return id;
    }

    public String getBookingId() {
        return bookingId;
    }

    public String getConversationId() {
        return conversationId;
    }

    public String getFromUserId() {
        return fromUserId;
    }

    public String getReceiverId() {
        return receiverId;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}