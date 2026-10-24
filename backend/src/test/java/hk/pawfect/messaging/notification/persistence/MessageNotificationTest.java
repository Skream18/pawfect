package hk.pawfect.messaging.notification.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class MessageNotificationTest {

    // TC-MSG-39: short text is used as the preview as it is.
    @Test
    void shortTextIsUsedAsThePreview() {
        assertEquals("Hello", MessageNotification.previewOf("Hello"));
    }

    // TC-MSG-40: long text is cut to 80 characters and ends with "...".
    @Test
    void longTextIsTruncated() {
        String preview = MessageNotification.previewOf("a".repeat(200));

        assertEquals(80, preview.length());
        assertTrue(preview.endsWith("..."));
    }

    // TC-MSG-41: boundary test: exactly 80 characters is kept, 81 is cut.
    @Test
    void previewBoundaryIs80Characters() {
        assertEquals("a".repeat(80), MessageNotification.previewOf("a".repeat(80)));
        assertEquals(80, MessageNotification.previewOf("a".repeat(81)).length());
    }

    // TC-MSG-42: empty or missing text gets a default preview.
    @Test
    void emptyTextGetsDefaultPreview() {
        assertEquals("New message", MessageNotification.previewOf(null));
        assertEquals("New message", MessageNotification.previewOf("   "));
    }
}