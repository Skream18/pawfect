package hk.pawfect.messaging.command;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hk.pawfect.messaging.MediaFile;
import hk.pawfect.messaging.MessageService;
import hk.pawfect.messaging.notification.NotificationService;
import hk.pawfect.messaging.persistence.MediaAttachment;
import hk.pawfect.messaging.persistence.MediaMessage;
import hk.pawfect.messaging.persistence.MediaType;
import hk.pawfect.messaging.persistence.PhotoMessage;
import hk.pawfect.messaging.persistence.VideoMessage;
import hk.pawfect.shared.Actor;

class CmdSendMediaMessageTest {

    private final MessageService messages = mock(MessageService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final Instant now = Instant.now();
    private final Actor owner = Actor.owner("mei");
    private final List<MediaFile> files = List.of(new MediaFile("file-1", 250));

    private final PhotoMessage photo = new PhotoMessage("m1", "b1", "c1", "mei", "wing",
            List.of(new MediaAttachment("a1", "photo-1.jpg", MediaType.PHOTO, 250, now, "mei")), now);
    private final VideoMessage video = new VideoMessage("m2", "b1", "c1", "mei", "wing",
            List.of(new MediaAttachment("a2", "clip-1.mp4", MediaType.VIDEO, 5000, now, "mei")), 12, now);

    // TC-MSG-70: a photo command sends a photo through the service and then notifies for that same message.
    @Test
    void photoCommandSendsAPhotoAndNotifies() {
        when(messages.sendPhoto(owner, "b1", files, now)).thenReturn(photo);

        MediaMessage result = new CmdSendMediaMessage(
                messages, notifications, owner, "b1", MediaType.PHOTO, files, null, now).execute();

        assertSame(photo, result);
        verify(notifications).onMessageReceived(photo);
        verify(messages, never()).sendVideo(any(), any(), any(), anyInt(), any());
    }

    // TC-MSG-71: a video command sends a video with its duration and then notifies.
    @Test
    void videoCommandSendsAVideoAndNotifies() {
        when(messages.sendVideo(owner, "b1", files, 12, now)).thenReturn(video);

        MediaMessage result = new CmdSendMediaMessage(
                messages, notifications, owner, "b1", MediaType.VIDEO, files, 12, now).execute();

        assertSame(video, result);
        verify(notifications).onMessageReceived(video);
        verify(messages, never()).sendPhoto(any(), any(), any(), any());
    }

    // TC-MSG-72: if the notification fails, the media message is still sent and returned.
    @Test
    void notificationFailureDoesNotFailTheMediaSend() {
        when(messages.sendPhoto(owner, "b1", files, now)).thenReturn(photo);
        doThrow(new IllegalStateException("db down")).when(notifications).onMessageReceived(any());

        MediaMessage result = new CmdSendMediaMessage(
                messages, notifications, owner, "b1", MediaType.PHOTO, files, null, now).execute();

        assertSame(photo, result);
    }

    // TC-MSG-73: no file type is refused, and nothing is sent or notified.
    @Test
    void missingFileTypeIsRefused() {
        CmdSendMediaMessage command = new CmdSendMediaMessage(
                messages, notifications, owner, "b1", null, files, null, now);

        assertThrows(IllegalArgumentException.class, command::execute);

        verify(messages, never()).sendPhoto(any(), any(), any(), any());
        verify(messages, never()).sendVideo(any(), any(), any(), anyInt(), any());
        verify(notifications, never()).onMessageReceived(any());
    }
}