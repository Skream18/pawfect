package hk.pawfect.messaging;

import io.swagger.v3.oas.annotations.media.Schema;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** The JSON body of "send a message": {"text": "Hello!"}. Checking the text happens in MessageService. */
public record MessageCreateRequest(@Schema(requiredMode = REQUIRED) String text) {
}