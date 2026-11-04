package hk.pawfect.messaging.command;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import hk.pawfect.messaging.MediaFile;
import hk.pawfect.messaging.MessageService;
import hk.pawfect.messaging.notification.NotificationService;
import hk.pawfect.messaging.persistence.MediaMessage;
import hk.pawfect.messaging.persistence.MediaType;
import hk.pawfect.shared.Actor;

// Send Photo / Send Video as one command.
public class CmdSendMediaMessage implements Command<MediaMessage> {

    private static final Logger log = LoggerFactory.getLogger(CmdSendMediaMessage.class);

    private final MessageService receiver;
    private final NotificationService notifications;
    private final Actor sender;
    private final String bookingId;
    private final MediaType fileType;
    private final List<MediaFile> files;
    // Length of the video in seconds. Only used for videos, so null for photos.
    private final Integer durationSeconds;
    private final Instant now;

    public CmdSendMediaMessage(MessageService receiver, NotificationService notifications, Actor sender,
                               String bookingId, MediaType fileType, List<MediaFile> files,
                               Integer durationSeconds, Instant now) {
        this.receiver = receiver;
        this.notifications = notifications;
        this.sender = sender;
        this.bookingId = bookingId;
        this.fileType = fileType;
        this.files = files;
        this.durationSeconds = durationSeconds;
        this.now = now;
    }

    @Override
    public MediaMessage execute() {
        if (fileType == null) {
            throw new IllegalArgumentException("Choose a photo or a video.");
        }

        // 1. Save the message through the branch that matches the file type.
        MediaMessage saved = switch (fileType) {
            case PHOTO -> receiver.sendPhoto(sender, bookingId, files, now);
            case VIDEO -> receiver.sendVideo(sender, bookingId, files,
                    durationSeconds == null ? 0 : durationSeconds, now);
        };

        // 2. Notify the receiver. The message is already saved, so a notification problem must not fail the send.
        try {
            notifications.onMessageReceived(saved);
        } catch (RuntimeException e) {
            log.warn("Message {} was saved but its notification failed", saved.getId(), e);
        }
        return saved;
    }
}