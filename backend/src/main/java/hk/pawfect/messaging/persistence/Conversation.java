package hk.pawfect.messaging.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// One chat between the owner and the sitter of one booking (the "Conversation" class in the UML).
@Entity
@Table(name = "conversations")
public class Conversation {

    @Id
    private String conversationId;

    // unique = true: a booking can only ever have one conversation.
    @Column(nullable = false, unique = true)
    private String bookingId;

    @Column(nullable = false)
    private String ownerId;

    @Column(nullable = false)
    private String sitterId;

    @Column(nullable = false)
    private Instant createdAt;

    protected Conversation() {
    }

    public Conversation(String conversationId, String bookingId, String ownerId, String sitterId, Instant createdAt) {
        this.conversationId = conversationId;
        this.bookingId = bookingId;
        this.ownerId = ownerId;
        this.sitterId = sitterId;
        this.createdAt = createdAt;
    }

    public String getConversationId() { return conversationId; }
    public String getBookingId() { return bookingId; }
    public String getOwnerId() { return ownerId; }
    public String getSitterId() { return sitterId; }
    public Instant getCreatedAt() { return createdAt; }
}