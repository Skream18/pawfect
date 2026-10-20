package hk.pawfect.messaging;

import java.time.Instant;

import hk.pawfect.messaging.persistence.ChatMessage;
import io.swagger.v3.oas.annotations.media.Schema;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/**
 * What the API sends to the browser for one message. A "record" is a Java class that is just its fields.
 * The field names match the front end's Message type (frontend/src/api/provisional.ts) so no conversion is needed.
 * (The front end's optional "media" field is left out until photo/video updates exist.)
 */
public record MessageView(
        // @Schema(requiredMode = REQUIRED) tells the generated API description that this field is always present.
        @Schema(requiredMode = REQUIRED) String id,
        @Schema(requiredMode = REQUIRED) String bookingId,
        // No REQUIRED here: it is null for SYSTEM messages.
        String fromUserId,
        @Schema(requiredMode = REQUIRED) MessageKind kind,
        String text,
        @Schema(requiredMode = REQUIRED) Instant sentAt) {

    // Copies a stored message into its API form.
    static MessageView of(ChatMessage m) {
        return new MessageView(m.getId(), m.getBookingId(), m.getFromUserId(), m.getKind(), m.getText(), m.getSentAt());
    }
}