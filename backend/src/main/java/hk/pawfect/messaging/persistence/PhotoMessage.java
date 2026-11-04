package hk.pawfect.messaging.persistence;

import java.time.Instant;
import java.util.List;

import hk.pawfect.messaging.MessageKind;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

// A message that carries one or more photos. Same table as TextMessage (single-table inheritance), kind = "PHOTO".
@Entity
@DiscriminatorValue("PHOTO")
public class PhotoMessage extends MediaMessage {

    protected PhotoMessage() {
    }

    public PhotoMessage(String id, String bookingId, String conversationId, String fromUserId, String receiverId,
                        List<MediaAttachment> attachments, Instant sentAt) {
        super(id, bookingId, conversationId, fromUserId, receiverId, attachments, MediaType.PHOTO, sentAt);
    }

    @Override
    public MessageKind getKind() {
        return MessageKind.PHOTO;
    }
}