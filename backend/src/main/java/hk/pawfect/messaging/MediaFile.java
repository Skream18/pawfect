package hk.pawfect.messaging;

import io.swagger.v3.oas.annotations.media.Schema;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

// One file the sender wants to attach: where it is and how big it is (in KB).
// There is no upload yet, so the location is just a string given by the caller.
public record MediaFile(
        @Schema(requiredMode = REQUIRED, description = "A label for the file. The file itself is not stored.") String fileUrl,
        @Schema(requiredMode = REQUIRED, description = "Size of the file in KB.") int fileSizeKb) {
}