package hk.pawfect.messaging.notification.persistence;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import hk.pawfect.messaging.persistence.MediaAttachment;
import hk.pawfect.messaging.persistence.MediaType;
import hk.pawfect.messaging.persistence.PhotoMessage;
import hk.pawfect.messaging.persistence.VideoMessage;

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

    // TC-MSG-80: a media message has no text, so its notification preview says what was sent.
    @Test
    void mediaMessagePreviewsSayWhatWasSent() {
        Instant now = Instant.now();
        MediaAttachment photo1 = new MediaAttachment("a1", "p1.jpg", MediaType.PHOTO, 100, now, "mei");
        MediaAttachment photo2 = new MediaAttachment("a2", "p2.jpg", MediaType.PHOTO, 100, now, "mei");
        MediaAttachment clip = new MediaAttachment("a3", "v1.mp4", MediaType.VIDEO, 5000, now, "mei");

        PhotoMessage onePhoto = new PhotoMessage("m1", "b1", "c1", "mei", "wing", List.of(photo1), now);
        PhotoMessage twoPhotos = new PhotoMessage("m2", "b1", "c1", "mei", "wing", List.of(photo1, photo2), now);
        VideoMessage video = new VideoMessage("m3", "b1", "c1", "mei", "wing", List.of(clip), 12, now);

        assertEquals("Sent a photo", new MessageNotification("n1", onePhoto, now).getPreview());
        assertEquals("Sent 2 photos", new MessageNotification("n2", twoPhotos, now).getPreview());
        assertEquals("Sent a video", new MessageNotification("n3", video, now).getPreview());
    }
}