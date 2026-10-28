package hk.pawfect.messaging;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingNotFoundException;
import hk.pawfect.booking.BookingService;
import hk.pawfect.messaging.persistence.Conversation;
import hk.pawfect.messaging.persistence.ConversationRepository;
import hk.pawfect.messaging.persistence.MediaAttachment;
import hk.pawfect.messaging.persistence.MediaType;
import hk.pawfect.messaging.persistence.Message;
import hk.pawfect.messaging.persistence.MessageRepository;
import hk.pawfect.messaging.persistence.PhotoMessage;
import hk.pawfect.messaging.persistence.TextMessage;
import hk.pawfect.messaging.persistence.VideoMessage;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.IllegalTransitionException;
import hk.pawfect.shared.Role;

// @Service lets Spring create one instance of this class and hand it to whoever needs it (the controller).
@Service
public class MessageService {

    // The longest message we accept. Must not be larger than the column length in Message (2000).
    static final int MAX_TEXT_LENGTH = 2000;

    // How many photos (or videos) one message may carry, and how big one file may be (20 MB, in KB).
    static final int MAX_ATTACHMENTS = 10;
    static final int MAX_FILE_SIZE_KB = 20 * 1024;

    private final BookingService bookings;
    private final MessageRepository messages;
    private final ConversationRepository conversations;

    public MessageService(BookingService bookings, MessageRepository messages,
                             ConversationRepository conversations) {
        this.bookings = bookings;
        this.messages = messages;
        this.conversations = conversations;
    }

    /**
     * Send Text Message. Returns the saved message.
     * Failures, as seen by the API caller: 404 (not your booking), 400 (empty or too long), 409 (chat is read-only).
     */
    // @Transactional: if anything below throws, nothing is saved. Reads below do not need it.
    @Transactional
    public TextMessage sendText(Actor sender, String bookingId, String text, Instant now) {
        // find the booking
        Booking booking = requireParty(sender, bookingId);

        // validate the text
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Write a message first.");
        }

        String cleaned = text.trim();
        if (cleaned.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("Messages can be at most " + MAX_TEXT_LENGTH + " characters.");
        }

        // checking status to chat
        requireChatOpen(booking, sender, now);

        // build the message
        // refactor: linking the message to Conversation via ConversationId
        Conversation convo = conversationFor(booking, now);
        TextMessage message = new TextMessage(
            UUID.randomUUID().toString(), bookingId, convo.getConversationId(),
            sender.userId(), receiverOf(sender, booking), cleaned, now);
        return messages.save(message);
    }

    /**
     * Send Photo Message (report 3.4.2). One or more photos in one message. Same failures as sendText:
     * 404 (not your booking), 400 (no photo, too many, too big), 409 (chat is read-only).
     */
    @Transactional
    public PhotoMessage sendPhoto(Actor sender, String bookingId, List<MediaFile> files, Instant now) {
        Booking booking = requireParty(sender, bookingId);
        List<MediaAttachment> attachments = toAttachments(files, MediaType.PHOTO, sender, now);
        requireChatOpen(booking, sender, now);

        Conversation convo = conversationFor(booking, now);
        PhotoMessage message = new PhotoMessage(
            UUID.randomUUID().toString(), bookingId, convo.getConversationId(),
            sender.userId(), receiverOf(sender, booking), attachments, now);
        return messages.save(message);
    }

    /**
     * Send Video Message (report 3.4.2). One or more videos in one message, with the video's length in seconds.
     * Same failures as sendPhoto, plus 400 if the duration is 0 or less.
     */
    @Transactional
    public VideoMessage sendVideo(Actor sender, String bookingId, List<MediaFile> files, int durationSeconds,
                                  Instant now) {
        Booking booking = requireParty(sender, bookingId);
        List<MediaAttachment> attachments = toAttachments(files, MediaType.VIDEO, sender, now);
        if (durationSeconds <= 0) {
            throw new IllegalArgumentException("A video must be longer than 0 seconds.");
        }
        requireChatOpen(booking, sender, now);

        Conversation convo = conversationFor(booking, now);
        VideoMessage message = new VideoMessage(
            UUID.randomUUID().toString(), bookingId, convo.getConversationId(),
            sender.userId(), receiverOf(sender, booking), attachments, durationSeconds, now);
        return messages.save(message);
    }

    /**
     * View Chat History: every message of the booking, oldest first. An empty list means "nothing said yet"
     * (the screen shows its own "empty conversation" prompt for that).
     * Reading is allowed even after the booking has ended: the chat becomes read-only, not hidden.
     */
    public List<Message> history(Actor reader, String bookingId) {
        // Same party check as sending, so strangers can't read someone else's chat.
        requireParty(reader, bookingId);
        return messages.findByBookingIdOrderBySentAtAsc(bookingId);
    }

    /**
     * Finds the booking, and only returns it if {@code actor} is its owner or its sitter.
     * Everyone else (another owner, another sitter, even an admin) gets "not found": chats are private,
     * and "not found" doesn't reveal that the booking exists.
     */
    private Booking requireParty(Actor actor, String bookingId) {
        // BookingService.find throws BookingNotFoundException (-> HTTP 404) if the booking doesn't exist
        // or isn't visible to this actor.
        Booking booking = bookings.find(bookingId, actor);

        // Visible isn't enough: admins can see bookings, but they are not part of the conversation.
        boolean isOwner = actor.is(Role.OWNER, booking.ownerId());
        boolean isSitter = actor.is(Role.SITTER, booking.sitterId());
        if (!isOwner && !isSitter) {
            throw new BookingNotFoundException(bookingId);
        }
        return booking;
    }

    // Asks the booking whether chatting is allowed right now (shared by text, photo and video).
    // SEND_MESSAGE is allowed while Pending, Confirmed and In progress, and not once the booking has ended.
    private void requireChatOpen(Booking booking, Actor sender, Instant now) {
        try {
            booking.sendMessage(sender, now);
        } catch (IllegalTransitionException e) {
            // if the status is "CANCELLED", it will throw an error
            throw new IllegalStateException("Messages are read-only now that this booking has ended.");
        }
    }

    // Checks the files the sender wants to attach and turns them into MediaAttachments of the given type.
    private List<MediaAttachment> toAttachments(List<MediaFile> files, MediaType type, Actor sender, Instant now) {
        String what = type == MediaType.PHOTO ? "photo" : "video";
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("Choose a " + what + " first.");
        }
        if (files.size() > MAX_ATTACHMENTS) {
            throw new IllegalArgumentException("You can send at most " + MAX_ATTACHMENTS + " " + what + "s at a time.");
        }
        List<MediaAttachment> attachments = new ArrayList<>();
        for (MediaFile file : files) {
            if (file == null) {
                throw new IllegalArgumentException("Choose a " + what + " first.");
            }
            if (file.fileSizeKb() > MAX_FILE_SIZE_KB) {
                throw new IllegalArgumentException("A " + what + " can be at most " + (MAX_FILE_SIZE_KB / 1024) + " MB.");
            }
            // MediaAttachment itself refuses a blank file location and a size of 0.
            attachments.add(new MediaAttachment(UUID.randomUUID().toString(), file.fileUrl(), type,
                    file.fileSizeKb(), now, sender.userId()));
        }
        return attachments;
    }

    // The booking's conversation, created the first time someone writes in it.
    private Conversation conversationFor(Booking booking, Instant now) {
        return conversations.findByBookingId(booking.id())
                .orElseGet(() -> conversations.save(new Conversation(
                        UUID.randomUUID().toString(), booking.id(), booking.ownerId(), booking.sitterId(), now)));
    }

    // The other participant of the booking: the sitter if the owner is writing, otherwise the owner.
    private String receiverOf(Actor sender, Booking booking) {
        return sender.is(Role.OWNER, booking.ownerId()) ? booking.sitterId() : booking.ownerId();
    }
}