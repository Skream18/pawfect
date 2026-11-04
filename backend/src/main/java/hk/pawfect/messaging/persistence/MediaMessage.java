package hk.pawfect.messaging.persistence;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;

// Shared parent of PhotoMessage and VideoMessage: a message that carries attachments. The attachment list is mapped
// once, here, because Hibernate refuses the same list mapped separately in two sibling classes.
@Entity
public abstract class MediaMessage extends Message {

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "message_id", nullable = false)
    private List<MediaAttachment> attachments = new ArrayList<>();

    protected MediaMessage() {
    }

    // allowedType is the only kind of file this message may carry (photos for PhotoMessage, videos for VideoMessage).
    protected MediaMessage(String id, String bookingId, String conversationId, String fromUserId, String receiverId,
                           List<MediaAttachment> attachments, MediaType allowedType, Instant sentAt) {
        super(id, bookingId, conversationId, fromUserId, receiverId, sentAt);
        String what = allowedType == MediaType.PHOTO ? "photo" : "video";
        if (attachments == null || attachments.isEmpty()) {
            throw new IllegalArgumentException("Choose a " + what + " first.");
        }
        for (MediaAttachment attachment : attachments) {
            if (attachment.getFileType() != allowedType) {
                throw new IllegalArgumentException("A " + what + " message can only contain " + what + "s.");
            }
        }
        this.attachments = new ArrayList<>(attachments);
    }

    // A photo or video message has no text.
    @Override
    public String getText() {
        return null;
    }

    public List<MediaAttachment> getAttachments() {
        return Collections.unmodifiableList(attachments);
    }
}