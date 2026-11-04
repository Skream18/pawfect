package hk.pawfect.messaging.persistence;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

import hk.pawfect.messaging.MessageKind;

class MediaMessageTest {

    private final Instant now = Instant.now();

    private MediaAttachment photoFile() {
        return new MediaAttachment("a1", "photo-1.jpg", MediaType.PHOTO, 250, now, "mei");
    }

    private MediaAttachment videoFile() {
        return new MediaAttachment("a2", "clip-1.mp4", MediaType.VIDEO, 5000, now, "wing");
    }

    // TC-MSG-65: a PhotoMessage reports its own kind, keeps its attachments and receiver, and has no text.
    @Test
    void photoMessageKnowsItsKindAndAttachments() {
        PhotoMessage photo = new PhotoMessage("m1", "b1", "c1", "mei", "wing", List.of(photoFile()), now);

        assertEquals(MessageKind.PHOTO, photo.getKind());
        assertEquals(1, photo.getAttachments().size());
        assertEquals("photo-1.jpg", photo.getAttachments().get(0).getUrl());
        assertEquals("wing", photo.getReceiverId());
        assertNull(photo.getText());
    }

    // TC-MSG-66: a VideoMessage reports its own kind and keeps its attachments and duration.
    @Test
    void videoMessageKnowsItsKindAndDuration() {
        VideoMessage video = new VideoMessage("m2", "b1", "c1", "wing", "mei", List.of(videoFile()), 12, now);

        assertEquals(MessageKind.VIDEO, video.getKind());
        assertEquals("clip-1.mp4", video.getAttachments().get(0).getUrl());
        assertEquals(12, video.getDurationSeconds());
        assertNull(video.getText());
    }

    // TC-MSG-67: a media message needs at least one attachment of the right type, and a video a duration above 0.
    @Test
    void mediaMessagesRefuseMissingOrWrongAttachmentsAndBadDuration() {
        assertThrows(IllegalArgumentException.class,
                () -> new PhotoMessage("m1", "b1", "c1", "mei", "wing", null, now));
        assertThrows(IllegalArgumentException.class,
                () -> new PhotoMessage("m1", "b1", "c1", "mei", "wing", List.of(), now));
        assertThrows(IllegalArgumentException.class,
                () -> new PhotoMessage("m1", "b1", "c1", "mei", "wing", List.of(videoFile()), now));
        assertThrows(IllegalArgumentException.class,
                () -> new VideoMessage("m2", "b1", "c1", "wing", "mei", List.of(photoFile()), 12, now));
        assertThrows(IllegalArgumentException.class,
                () -> new VideoMessage("m2", "b1", "c1", "wing", "mei", List.of(videoFile()), 0, now));
        assertThrows(IllegalArgumentException.class,
                () -> new VideoMessage("m2", "b1", "c1", "wing", "mei", List.of(videoFile()), -5, now));
    }

    // TC-MSG-69: an attachment needs a file location, a type and a size above 0, and trims the location.
    @Test
    void attachmentRefusesBadFileDetails() {
        assertThrows(IllegalArgumentException.class,
                () -> new MediaAttachment("a1", "   ", MediaType.PHOTO, 250, now, "mei"));
        assertThrows(IllegalArgumentException.class,
                () -> new MediaAttachment("a1", "photo-1.jpg", null, 250, now, "mei"));
        assertThrows(IllegalArgumentException.class,
                () -> new MediaAttachment("a1", "photo-1.jpg", MediaType.PHOTO, 0, now, "mei"));

        assertEquals("photo-1.jpg",
                new MediaAttachment("a1", "  photo-1.jpg  ", MediaType.PHOTO, 250, now, "mei").getUrl());
    }
}