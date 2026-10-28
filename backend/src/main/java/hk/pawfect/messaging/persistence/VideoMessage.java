package hk.pawfect.messaging.persistence;

import java.time.Instant;
import java.util.List;

import hk.pawfect.messaging.MessageKind;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

// A message that carries one or more videos. Same table as TextMessage (single-table inheritance), kind = "VIDEO".
@Entity
@DiscriminatorValue("VIDEO")
public class VideoMessage extends MediaMessage {

    // The UML's duration : int, in seconds. Integer (not int) because rows of other message types have no value here.
    private Integer durationSeconds;

    protected VideoMessage() {
    }

    public VideoMessage(String id, String bookingId, String conversationId, String fromUserId, String receiverId,
                        List<MediaAttachment> attachments, int durationSeconds, Instant sentAt) {
        super(id, bookingId, conversationId, fromUserId, receiverId, attachments, MediaType.VIDEO, sentAt);
        if (durationSeconds <= 0) {
            throw new IllegalArgumentException("A video must be longer than 0 seconds.");
        }
        this.durationSeconds = durationSeconds;
    }

    @Override
    public MessageKind getKind() {
        return MessageKind.VIDEO;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }
}