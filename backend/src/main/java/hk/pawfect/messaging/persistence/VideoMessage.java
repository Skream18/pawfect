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

// A message that carries one or more videos. Same table as TextMessage (single-table inheritance), kind = "VIDEO".
@Entity
@DiscriminatorValue("VIDEO")
public class VideoMessage extends Message {

    // The UML's attachment : List<MediaAttachment> (1..*), same mapping as PhotoMessage.
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "message_id", nullable = false)
    private List<MediaAttachment> attachments = new ArrayList<>();

    private Integer durationSeconds;

    protected VideoMessage() {
    }

    public VideoMessage(String id, String bookingId, String conversationId, String fromUserId, String receiverId,
                        List<MediaAttachment> attachments, int durationSeconds, Instant sentAt) {
        super(id, bookingId, conversationId, fromUserId, receiverId, sentAt);
        if (attachments == null || attachments.isEmpty()) {
            throw new IllegalArgumentException("Choose a video first.");
        }
        for (MediaAttachment attachment : attachments) {
            if (attachment.getFileType() != MediaType.VIDEO) {
                throw new IllegalArgumentException("A video message can only contain videos.");
            }
        }
        if (durationSeconds <= 0) {
            throw new IllegalArgumentException("A video must be longer than 0 seconds.");
        }
        this.attachments = new ArrayList<>(attachments);
        this.durationSeconds = durationSeconds;
    }

    @Override
    public MessageKind getKind() {
        return MessageKind.VIDEO;
    }

    // A video message has no text.
    @Override
    public String getText() {
        return null;
    }

    public List<MediaAttachment> getAttachments() {
        return Collections.unmodifiableList(attachments);
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }
}