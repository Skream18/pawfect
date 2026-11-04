package hk.pawfect.messaging;

import java.util.List;

import hk.pawfect.messaging.persistence.MediaType;
import io.swagger.v3.oas.annotations.media.Schema;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

// The body of "send a photo or video message": which kind, the files, and (for videos) the length in seconds.
public record MediaMessageCreateRequest(
        @Schema(requiredMode = REQUIRED) MediaType fileType,
        @Schema(requiredMode = REQUIRED) List<MediaFile> files,
        @Schema(description = "Length of the video in seconds. Only for videos.") Integer durationSeconds) {
}