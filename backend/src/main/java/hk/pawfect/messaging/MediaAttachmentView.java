package hk.pawfect.messaging;

import hk.pawfect.messaging.persistence.MediaAttachment;
import hk.pawfect.messaging.persistence.MediaType;
import io.swagger.v3.oas.annotations.media.Schema;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

// What the API sends for one attachment of a photo or video message.
public record MediaAttachmentView(
        @Schema(requiredMode = REQUIRED) String attachmentId,
        @Schema(requiredMode = REQUIRED) String fileUrl,
        @Schema(requiredMode = REQUIRED) MediaType fileType,
        @Schema(requiredMode = REQUIRED) int fileSizeKb) {

    static MediaAttachmentView of(MediaAttachment a) {
        return new MediaAttachmentView(a.getAttachmentId(), a.getUrl(), a.getFileType(), a.getFileSizeKb());
    }
}