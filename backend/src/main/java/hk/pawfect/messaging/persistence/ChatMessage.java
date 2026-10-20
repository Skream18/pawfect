package hk.pawfect.messaging.persistence;

import java.time.Instant;

import hk.pawfect.messaging.MessageKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * One message in a booking's chat, stored as one row of the "chat_messages" table in Postgres.
 *
 * CYCLE 1 SHORTCUT: this single class is both the database row and the domain object, and it has no behaviour of
 * its own. The UML in the report splits this into TextMessage / PhotoMessage / VideoMessage inside a Conversation.
 * That split is the refactoring for Cycle 2.
 */
// @Entity tells JPA (Hibernate) "this class maps to a database table".
@Entity
// @Table names the table. The index makes "all messages of one booking" fast, because that is the only query we run.
@Table(name = "chat_messages", indexes = @Index(name = "idx_chat_messages_booking", columnList = "bookingId"))
public class ChatMessage {

    // @Id marks the primary key. We generate a random UUID string ourselves (same style as Booking ids).
    @Id
    private String id;

    // Which booking's chat this message belongs to. Plain string, no database foreign key, because
    // bookings are a separate module (the same approach BookingEntity uses for owner and sitter ids).
    @Column(nullable = false)
    private String bookingId;

    // The user id of whoever wrote it (e.g. "mei", "wing"). Null for SYSTEM messages, which nobody wrote.
    private String fromUserId;

    // Store the enum as its name ("TEXT") instead of a number, so the table stays readable if the enum is reordered.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MessageKind kind;

    // The message body. 2000 matches MessageService.MAX_TEXT_LENGTH.
    @Column(length = 2000)
    private String text;

    // When the message was sent, according to the app clock (which the demo bar can move).
    @Column(nullable = false)
    private Instant sentAt;

    // JPA needs an empty constructor to build objects when it reads rows. "protected" keeps other code from using it.
    protected ChatMessage() {
    }

    // The constructor our own code uses to make a new message.
    public ChatMessage(String id, String bookingId, String fromUserId, MessageKind kind, String text, Instant sentAt) {
        this.id = id;
        this.bookingId = bookingId;
        this.fromUserId = fromUserId;
        this.kind = kind;
        this.text = text;
        this.sentAt = sentAt;
    }

    // Plain getters, one per field. There are no setters: a sent message never changes.
    public String getId() {
        return id;
    }

    public String getBookingId() {
        return bookingId;
    }

    public String getFromUserId() {
        return fromUserId;
    }

    public MessageKind getKind() {
        return kind;
    }

    public String getText() {
        return text;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}