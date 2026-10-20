package hk.pawfect.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingNotFoundException;
import hk.pawfect.booking.BookingService;
import hk.pawfect.messaging.persistence.ChatMessage;
import hk.pawfect.messaging.persistence.ChatMessageRepository;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.IllegalTransitionException;
import hk.pawfect.shared.Role;

/**
 * Booking chat use cases: Send Text Message (report 3.4.1) and View Chat History (report 3.4.4).
 *
 * CYCLE 1 SHORTCUT: everything lives in this one class (checking permission, validating, building the message,
 * saving it). The UML splits this across a command object, a Conversation and a NotificationService. Splitting
 * it up is the Cycle 2 refactoring.
 */
// @Service lets Spring create one instance of this class and hand it to whoever needs it (the controller).
@Service
public class MessageService {

    // The longest message we accept. Must not be larger than the column length in ChatMessage (2000).
    static final int MAX_TEXT_LENGTH = 2000;

    // We need two helpers: BookingService (to look the booking up) and our own repository (to save messages).
    private final BookingService bookings;
    private final ChatMessageRepository messages;

    // Spring passes the two helpers in when it creates this service ("constructor injection").
    public MessageService(BookingService bookings, ChatMessageRepository messages) {
        this.bookings = bookings;
        this.messages = messages;
    }

    /**
     * Send Text Message. Returns the saved message.
     * Failures, as seen by the API caller: 404 (not your booking), 400 (empty or too long), 409 (chat is read-only).
     */
    // @Transactional: if anything below throws, nothing is saved. Reads below do not need it.
    @Transactional
    public ChatMessage sendText(Actor sender, String bookingId, String text, Instant now) {
        // Step 1: find the booking and make sure the sender is the owner or the sitter of it.
        Booking booking = requireParty(sender, bookingId);

        // Step 2: validate the text. A null or all-spaces message is refused with the same wording the screen used.
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Write a message first.");
        }
        // trim() removes spaces at both ends, so " hello " is stored as "hello".
        String cleaned = text.trim();
        if (cleaned.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("Messages can be at most " + MAX_TEXT_LENGTH + " characters.");
        }

        // Step 3: ask the booking whether chatting is allowed right now. The booking's state machine already knows:
        // SEND_MESSAGE is allowed while Pending, Confirmed and In progress, and not once the booking has ended.
        // (This is the existing State pattern code. We reuse it instead of copying the rule.)
        try {
            booking.sendMessage(sender, now);
        } catch (IllegalTransitionException e) {
            // The booking's own message ("SEND_MESSAGE is not allowed for OWNER from CANCELLED") is for developers.
            // IllegalStateException is turned into HTTP 409 by ApiExceptionHandler, with this friendlier text.
            throw new IllegalStateException("Messages are read-only now that this booking has ended.");
        }

        // Step 4: build the message and save it. UUID.randomUUID() makes a unique id.
        ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString(), bookingId, sender.userId(), MessageKind.TEXT, cleaned, now);
        return messages.save(message);
    }

    /**
     * View Chat History: every message of the booking, oldest first. An empty list means "nothing said yet"
     * (the screen shows its own "empty conversation" prompt for that).
     * Reading is allowed even after the booking has ended: the chat becomes read-only, not hidden.
     */
    public List<ChatMessage> history(Actor reader, String bookingId) {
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
}