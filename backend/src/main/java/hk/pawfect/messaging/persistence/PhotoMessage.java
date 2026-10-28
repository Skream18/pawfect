package hk.pawfect.messaging.persistence;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import hk.pawfect.messaging.MessageKind;
import jakarta.persistence.CascadeType;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;

// A message that carries one or more photos. Same table as TextMessage (single-table inheritance), kind = "PHOTO".
@Entity
@DiscriminatorValue("PHOTO")
public class PhotoMessage extends Message {

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "message_id", nullable = false)
    private List<MediaAttachment> attachments = new ArrayList<>();

    protected PhotoMessage() {
    }

    public PhotoMessage(String id, String bookingId, String conversationId, String fromUserId, String receiverId,
                        List<MediaAttachment> attachments, Instant sentAt) {
        super(id, bookingId, conversationId, fromUserId, receiverId, sentAt);
        if (attachments == null || attachments.isEmpty()) {
            throw new IllegalArgumentException("Choose a photo first.");
        }
        for (MediaAttachment attachment : attachments) {
            if (attachment.getFileType() != MediaType.PHOTO) {
                throw new IllegalArgumentException("A photo message can only contain photos.");
            }
        }
        this.attachments = new ArrayList<>(attachments);
    }

    @Override
    public MessageKind getKind() {
        return MessageKind.PHOTO;
    }

    // A photo message has no text.
    @Override
    public String getText() {
        return null;
    }

    public List<MediaAttachment> getAttachments() {
        return Collections.unmodifiableList(attachments);
    }
}