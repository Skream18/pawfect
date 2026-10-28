package hk.pawfect.messaging;

import java.time.Instant;
import java.util.List;

import hk.pawfect.messaging.persistence.MediaMessage;
import hk.pawfect.messaging.persistence.Message;
import hk.pawfect.messaging.persistence.VideoMessage;
import io.swagger.v3.oas.annotations.media.Schema;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/**
 * What the API sends to the browser for one message. A "record" is a Java class that is just its fields.
 * Text messages have an empty attachments list. Photo and video messages have their attachments, and videos
 * also have durationSeconds.
 */
public record MessageView(
        // @Schema(requiredMode = REQUIRED) tells the generated API description that this field is always present.
        @Schema(requiredMode = REQUIRED) String id,
        @Schema(requiredMode = REQUIRED) String bookingId,
        // No REQUIRED here: it is null for SYSTEM messages.
        String fromUserId,
        @Schema(requiredMode = REQUIRED) MessageKind kind,
        String text,
        @Schema(requiredMode = REQUIRED) Instant sentAt,
        @Schema(requiredMode = REQUIRED) List<MediaAttachmentView> attachments,
        Integer durationSeconds) {

    // Copies a stored message into its API form.
    static MessageView of(Message m) {
        List<MediaAttachmentView> attachments = List.of();
        if (m instanceof MediaMessage media) {
            attachments = media.getAttachments().stream().map(MediaAttachmentView::of).toList();
        }
        Integer duration = m instanceof VideoMessage video ? video.getDurationSeconds() : null;
        return new MessageView(m.getId(), m.getBookingId(), m.getFromUserId(), m.getKind(), m.getText(),
                m.getSentAt(), attachments, duration);
    }
}