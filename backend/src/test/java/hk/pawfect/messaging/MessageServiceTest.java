package hk.pawfect.messaging;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingNotFoundException;
import hk.pawfect.booking.BookingService;
import hk.pawfect.messaging.command.CmdSendTextMessage;
import hk.pawfect.messaging.command.Invoker;
import hk.pawfect.messaging.notification.NotificationService;
import hk.pawfect.messaging.persistence.ConversationRepository;
import hk.pawfect.messaging.persistence.MediaAttachment;
import hk.pawfect.messaging.persistence.MediaType;
import hk.pawfect.messaging.persistence.Message;
import hk.pawfect.messaging.persistence.MessageRepository;
import hk.pawfect.messaging.persistence.PhotoMessage;
import hk.pawfect.messaging.persistence.TextMessage;
import hk.pawfect.messaging.persistence.VideoMessage;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Money;

/**
 * Unit-level tests of MessageService (Send Text Message, View Chat History), run against the in-memory H2 database
 * from application-test.yml. Each test makes its own sitter, so tests can't see each other's bookings.
 *
 * Test-case ids (TC-MSG-xx) are for the report's test table.
 */
@SpringBootTest
@ActiveProfiles("test")
class MessageServiceTest {

    // The real services, wired by Spring (not mocks), so these tests also prove the pieces fit together.
    @Autowired
    private MessageService messages;

    @Autowired
    private BookingService bookings;

    @Autowired
    private ConversationRepository conversations;

    @Autowired
    private Invoker invoker;

    @Autowired
    private NotificationService notifications;

    @Autowired
    private MessageRepository messageRepository;

    // Fixed people. Mei is the owner in every test; each test gets a fresh sitter.
    private static final Actor OWNER = Actor.owner("mei");
    private static final Money RATE = Money.hkd(45_000);

    // ---- Sending: who may send, and when -----------------------------------------------------------------

    // TC-MSG-01: the owner can write on a request the sitter hasn't answered yet (report 3.4.1 precondition: "pending").
    @Test
    void ownerCanSendWhileBookingIsPending() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);

        Message sent = messages.sendText(OWNER, booking.id(), "Hi, do you take cats?", Instant.now());

        assertEquals("Hi, do you take cats?", sent.getText());
        assertEquals(MessageKind.TEXT, sent.getKind());
        assertEquals("mei", sent.getFromUserId());
        assertEquals(booking.id(), sent.getBookingId());
    }

    // TC-MSG-02: the sitter can reply while the booking is confirmed.
    @Test
    void sitterCanReplyWhileBookingIsConfirmed() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);
        bookings.act(booking.id(), sitter, BookingAction.ACCEPT, null, Instant.now());

        Message sent = messages.sendText(sitter, booking.id(), "Of course!", Instant.now());

        assertEquals(sitter.userId(), sent.getFromUserId());
    }

    // TC-MSG-03: chat stays open during the stay itself (booking in progress).
    @Test
    void canSendWhileBookingIsInProgress() {
        Actor sitter = newSitter();
        Booking booking = inProgress(sitter);

        Message sent = messages.sendText(sitter, booking.id(), "Bao is eating well", Instant.now());

        assertEquals("Bao is eating well", sent.getText());
    }

    // TC-MSG-04: after the owner cancels, nobody can send any more, but the message is a clear 409-style error.
    @Test
    void chatIsReadOnlyAfterCancellation() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);
        messages.sendText(OWNER, booking.id(), "Hello", Instant.now());
        bookings.act(booking.id(), OWNER, BookingAction.CANCEL, null, Instant.now());

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> messages.sendText(OWNER, booking.id(), "Are you there?", Instant.now()));
        assertEquals("Messages are read-only now that this booking has ended.", error.getMessage());
        // The old message can still be read.
        assertEquals(1, messages.history(OWNER, booking.id()).size());
    }

    // TC-MSG-05: a declined booking is also read-only.
    @Test
    void chatIsReadOnlyAfterDecline() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);
        bookings.act(booking.id(), sitter, BookingAction.DECLINE, null, Instant.now());

        assertThrows(IllegalStateException.class,
                () -> messages.sendText(sitter, booking.id(), "Sorry", Instant.now()));
    }

    // TC-MSG-06: a completed booking is read-only too (the owner then leaves a review instead).
    @Test
    void chatIsReadOnlyAfterCompletion() {
        Actor sitter = newSitter();
        Booking booking = completed(sitter);

        assertThrows(IllegalStateException.class,
                () -> messages.sendText(OWNER, booking.id(), "Thanks!", Instant.now()));
    }

    // ---- Sending: who may NOT send -----------------------------------------------------------------------

    // TC-MSG-07: an owner who isn't part of the booking gets "not found" (privacy: don't reveal it exists).
    @Test
    void anotherOwnerCannotSend() {
        Booking booking = newBooking(newSitter());

        assertThrows(BookingNotFoundException.class,
                () -> messages.sendText(Actor.owner("kit"), booking.id(), "Hi", Instant.now()));
    }

    // TC-MSG-08: same for a sitter who isn't the booking's sitter.
    @Test
    void anotherSitterCannotSend() {
        Booking booking = newBooking(newSitter());

        assertThrows(BookingNotFoundException.class,
                () -> messages.sendText(newSitter(), booking.id(), "Hi", Instant.now()));
    }

    // TC-MSG-09: admins can see bookings but are not part of the chat, so they can't write into it.
    @Test
    void adminCannotSend() {
        Booking booking = newBooking(newSitter());

        assertThrows(BookingNotFoundException.class,
                () -> messages.sendText(Actor.admin("sam"), booking.id(), "Hi", Instant.now()));
    }

    // TC-MSG-10: a booking id that doesn't exist.
    @Test
    void unknownBookingIsNotFound() {
        assertThrows(BookingNotFoundException.class,
                () -> messages.sendText(OWNER, "no-such-booking", "Hi", Instant.now()));
    }

    // ---- Sending: what the text must look like -----------------------------------------------------------

    // TC-MSG-11: empty, spaces-only and missing text are refused, and nothing is stored.
    @Test
    void blankTextIsRefused() {
        Booking booking = newBooking(newSitter());

        for (String bad : new String[] {null, "", "   ", "\n\t"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> messages.sendText(OWNER, booking.id(), bad, Instant.now()));
        }
        assertTrue(messages.history(OWNER, booking.id()).isEmpty());
    }

    // TC-MSG-12: boundary test: exactly 2000 characters is accepted, 2001 is refused.
    @Test
    void textLengthBoundaryIs2000Characters() {
        Booking booking = newBooking(newSitter());

        Message ok = messages.sendText(OWNER, booking.id(), "a".repeat(2000), Instant.now());
        assertEquals(2000, ok.getText().length());

        assertThrows(IllegalArgumentException.class,
                () -> messages.sendText(OWNER, booking.id(), "a".repeat(2001), Instant.now()));
    }

    // TC-MSG-13: spaces around the text are trimmed before saving.
    @Test
    void textIsTrimmed() {
        Booking booking = newBooking(newSitter());

        Message sent = messages.sendText(OWNER, booking.id(), "   hello   ", Instant.now());

        assertEquals("hello", sent.getText());
    }

    // ---- History -----------------------------------------------------------------------------------------

    // TC-MSG-14: a booking nobody has written in has an empty history (the screen shows its "empty chat" prompt).
    @Test
    void historyOfNewBookingIsEmpty() {
        Booking booking = newBooking(newSitter());

        assertTrue(messages.history(OWNER, booking.id()).isEmpty());
    }

    // TC-MSG-15: history is oldest first, whatever order the messages were saved in.
    @Test
    void historyIsOldestFirst() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);
        Instant base = Instant.now();

        // Saved newest first on purpose, to prove the ordering comes from sentAt and not from insertion order.
        messages.sendText(OWNER, booking.id(), "third", base.plus(Duration.ofMinutes(2)));
        messages.sendText(OWNER, booking.id(), "first", base);
        messages.sendText(OWNER, booking.id(), "second", base.plus(Duration.ofMinutes(1)));

        List<String> texts = messages.history(OWNER, booking.id()).stream().map(Message::getText).toList();
        assertEquals(List.of("first", "second", "third"), texts);
    }

    // TC-MSG-16: both parties see the same conversation.
    @Test
    void ownerAndSitterSeeTheSameHistory() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);
        Instant base = Instant.now();
        messages.sendText(OWNER, booking.id(), "question", base);
        messages.sendText(sitter, booking.id(), "answer", base.plusSeconds(5));

        assertEquals(2, messages.history(OWNER, booking.id()).size());
        assertEquals(2, messages.history(sitter, booking.id()).size());
    }

    // TC-MSG-17: a booking's history never contains another booking's messages.
    @Test
    void historyOnlyContainsThatBookingsMessages() {
        Booking first = newBooking(newSitter());
        Booking second = newBooking(newSitter());
        messages.sendText(OWNER, first.id(), "for the first", Instant.now());
        messages.sendText(OWNER, second.id(), "for the second", Instant.now());

        List<Message> history = messages.history(OWNER, first.id());

        assertEquals(1, history.size());
        assertEquals("for the first", history.get(0).getText());
    }

    // TC-MSG-18: strangers can't read a chat either.
    @Test
    void strangersCannotReadHistory() {
        Booking booking = newBooking(newSitter());
        messages.sendText(OWNER, booking.id(), "private", Instant.now());

        assertThrows(BookingNotFoundException.class, () -> messages.history(Actor.owner("kit"), booking.id()));
        assertThrows(BookingNotFoundException.class, () -> messages.history(newSitter(), booking.id()));
        assertThrows(BookingNotFoundException.class, () -> messages.history(Actor.admin("sam"), booking.id()));
    }

    // ---- Conversation and message types (Cycle 2 refactor) ------------------------------------------------

    // TC-MSG-27: nobody has written yet, so there is no conversation. The first message creates it.
    @Test
    void firstMessageCreatesTheConversation() {
        Booking booking = newBooking(newSitter());
        assertTrue(conversations.findByBookingId(booking.id()).isEmpty());

        messages.sendText(OWNER, booking.id(), "Hello", Instant.now());

        assertTrue(conversations.findByBookingId(booking.id()).isPresent());
    }

    // TC-MSG-28: later messages reuse the same conversation instead of creating a new one.
    @Test
    void laterMessagesShareTheSameConversation() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);

        TextMessage first = messages.sendText(OWNER, booking.id(), "one", Instant.now());
        TextMessage second = messages.sendText(sitter, booking.id(), "two", Instant.now());

        assertEquals(first.getConversationId(), second.getConversationId());
    }

    // TC-MSG-29: a saved text message comes back from the database as a TextMessage, not just a Message.
    @Test
    void historyReturnsTextMessageObjects() {
        Booking booking = newBooking(newSitter());
        messages.sendText(OWNER, booking.id(), "Hi", Instant.now());

        Message loaded = messages.history(OWNER, booking.id()).get(0);

        assertInstanceOf(TextMessage.class, loaded); // asserting correct TYPE of Message
        assertEquals(MessageKind.TEXT, loaded.getKind());
    }

    // TC-MSG-30: plain Java test with no Spring or database: a TextMessage reports its own kind and content.
    @Test
    void textMessageKnowsItsKindAndContent() {
        TextMessage message = new TextMessage("m1", "b1", "c1", "mei", "wing", "Hello", Instant.now());

        assertEquals(MessageKind.TEXT, message.getKind());
        assertEquals("Hello", message.getContent());
        assertEquals("Hello", message.getText());
        assertEquals("wing", message.getReceiverId());
    }

    // TC-MSG-34: sending through a command and the invoker saves the message, like calling the service directly.
    @Test
    void commandSendsMessageThroughInvoker() {
        Booking booking = newBooking(newSitter());

        TextMessage sent = invoker.execute(
                new CmdSendTextMessage(messages, notifications, OWNER, booking.id(), "via command", Instant.now()));

        assertEquals("via command", sent.getText());
        assertEquals(1, messages.history(OWNER, booking.id()).size());
    }

    // TC-MSG-35: when the owner writes, the receiver is the booking's sitter.
    @Test
    void ownersMessageIsAddressedToTheSitter() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);

        TextMessage sent = messages.sendText(OWNER, booking.id(), "Hi", Instant.now());

        assertEquals(sitter.userId(), sent.getReceiverId());
    }

    // TC-MSG-36: when the sitter writes, the receiver is the booking's owner.
    @Test
    void sittersMessageIsAddressedToTheOwner() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);

        TextMessage sent = messages.sendText(sitter, booking.id(), "Hello", Instant.now());

        assertEquals("mei", sent.getReceiverId());
    }

    // TC-MSG-68: photo and video messages (with their attachments) saved in the database come back from the history
    // as their own types, in time order, next to text messages. (They are saved straight through the repository
    // because there is no service method to send media yet.)
    @Test
    void historyReturnsTextPhotoAndVideoMessagesWithTheirAttachments() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);
        Instant base = Instant.now();
        messageRepository.save(new TextMessage(UUID.randomUUID().toString(), booking.id(), "c1",
                "mei", sitter.userId(), "look at Bao", base));
        messageRepository.save(new PhotoMessage(UUID.randomUUID().toString(), booking.id(), "c1",
                "mei", sitter.userId(),
                List.of(new MediaAttachment(UUID.randomUUID().toString(), "photo-1.jpg", MediaType.PHOTO, 250, base, "mei"),
                        new MediaAttachment(UUID.randomUUID().toString(), "photo-2.jpg", MediaType.PHOTO, 300, base, "mei")),
                base.plusSeconds(1)));
        messageRepository.save(new VideoMessage(UUID.randomUUID().toString(), booking.id(), "c1",
                sitter.userId(), "mei",
                List.of(new MediaAttachment(UUID.randomUUID().toString(), "clip-1.mp4", MediaType.VIDEO, 5000, base, sitter.userId())),
                12, base.plusSeconds(2)));

        List<Message> history = messages.history(OWNER, booking.id());

        assertEquals(3, history.size());
        assertInstanceOf(TextMessage.class, history.get(0));
        PhotoMessage photo = assertInstanceOf(PhotoMessage.class, history.get(1));
        assertEquals(List.of("photo-1.jpg", "photo-2.jpg"),
                photo.getAttachments().stream().map(MediaAttachment::getUrl).sorted().toList());
        VideoMessage video = assertInstanceOf(VideoMessage.class, history.get(2));
        assertEquals("clip-1.mp4", video.getAttachments().get(0).getUrl());
        assertEquals(12, video.getDurationSeconds());
        assertEquals(MessageKind.VIDEO, video.getKind());
    }

    // TC-MSG-74: the owner can send a photo message with two photos; it is addressed to the sitter and kept in the history.
    @Test
    void ownerCanSendAPhotoMessage() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);

        PhotoMessage sent = messages.sendPhoto(OWNER, booking.id(),
                List.of(new MediaFile("photo-1.jpg", 250), new MediaFile("photo-2.jpg", 300)), Instant.now());

        assertEquals(MessageKind.PHOTO, sent.getKind());
        assertEquals(2, sent.getAttachments().size());
        assertEquals("mei", sent.getAttachments().get(0).getUploadedBy());
        assertEquals(sitter.userId(), sent.getReceiverId());
        assertEquals(1, messages.history(OWNER, booking.id()).size());
    }

    // TC-MSG-75: the sitter can send a video message with its duration; it is addressed to the owner.
    @Test
    void sitterCanSendAVideoMessage() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);

        VideoMessage sent = messages.sendVideo(sitter, booking.id(),
                List.of(new MediaFile("clip-1.mp4", 5000)), 12, Instant.now());

        assertEquals(MessageKind.VIDEO, sent.getKind());
        assertEquals(12, sent.getDurationSeconds());
        assertEquals(sitter.userId(), sent.getFromUserId());
        assertEquals("mei", sent.getReceiverId());
    }

    // TC-MSG-76: bad media is refused (no files, too many, too big, empty file, blank location, zero duration)
    // and nothing is stored.
    @Test
    void badMediaIsRefusedAndNothingIsStored() {
        Booking booking = newBooking(newSitter());
        Instant now = Instant.now();
        List<MediaFile> ok = List.of(new MediaFile("v.mp4", 100));

        assertThrows(IllegalArgumentException.class, () -> messages.sendPhoto(OWNER, booking.id(), null, now));
        assertThrows(IllegalArgumentException.class, () -> messages.sendPhoto(OWNER, booking.id(), List.of(), now));
        assertThrows(IllegalArgumentException.class, () -> messages.sendPhoto(OWNER, booking.id(),
                Collections.nCopies(MessageService.MAX_ATTACHMENTS + 1, new MediaFile("p.jpg", 100)), now));
        assertThrows(IllegalArgumentException.class, () -> messages.sendPhoto(OWNER, booking.id(),
                List.of(new MediaFile("big.jpg", MessageService.MAX_FILE_SIZE_KB + 1)), now));
        assertThrows(IllegalArgumentException.class, () -> messages.sendPhoto(OWNER, booking.id(),
                List.of(new MediaFile("empty.jpg", 0)), now));
        assertThrows(IllegalArgumentException.class, () -> messages.sendPhoto(OWNER, booking.id(),
                List.of(new MediaFile("   ", 100)), now));
        assertThrows(IllegalArgumentException.class, () -> messages.sendVideo(OWNER, booking.id(), ok, 0, now));

        assertTrue(messages.history(OWNER, booking.id()).isEmpty());
    }

    // TC-MSG-77: boundary test: exactly 10 files and a file of exactly 20 MB are accepted.
    @Test
    void mediaLimitsAreInclusive() {
        Booking booking = newBooking(newSitter());

        PhotoMessage many = messages.sendPhoto(OWNER, booking.id(),
                Collections.nCopies(MessageService.MAX_ATTACHMENTS, new MediaFile("p.jpg", 100)), Instant.now());
        PhotoMessage big = messages.sendPhoto(OWNER, booking.id(),
                List.of(new MediaFile("big.jpg", MessageService.MAX_FILE_SIZE_KB)), Instant.now());

        assertEquals(MessageService.MAX_ATTACHMENTS, many.getAttachments().size());
        assertEquals(MessageService.MAX_FILE_SIZE_KB, big.getAttachments().get(0).getFileSizeKb());
    }

    // TC-MSG-78: media follows the same rules as text: strangers get "not found", and after cancellation it is a 409.
    @Test
    void mediaFollowsTheSameWhoAndWhenRulesAsText() {
        Booking booking = newBooking(newSitter());
        List<MediaFile> files = List.of(new MediaFile("p.jpg", 100));

        assertThrows(BookingNotFoundException.class,
                () -> messages.sendPhoto(Actor.owner("kit"), booking.id(), files, Instant.now()));
        assertThrows(BookingNotFoundException.class,
                () -> messages.sendVideo(Actor.admin("sam"), booking.id(), files, 5, Instant.now()));

        bookings.act(booking.id(), OWNER, BookingAction.CANCEL, null, Instant.now());
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> messages.sendPhoto(OWNER, booking.id(), files, Instant.now()));
        assertEquals("Messages are read-only now that this booking has ended.", error.getMessage());
        assertTrue(messages.history(OWNER, booking.id()).isEmpty());
    }

    // TC-MSG-79: text, photo and video messages of one booking all belong to the same conversation.
    @Test
    void textPhotoAndVideoShareOneConversation() {
        Actor sitter = newSitter();
        Booking booking = newBooking(sitter);
        List<MediaFile> files = List.of(new MediaFile("f", 100));

        TextMessage text = messages.sendText(OWNER, booking.id(), "hello", Instant.now());
        PhotoMessage photo = messages.sendPhoto(OWNER, booking.id(), files, Instant.now());
        VideoMessage video = messages.sendVideo(sitter, booking.id(), files, 5, Instant.now());

        assertEquals(text.getConversationId(), photo.getConversationId());
        assertEquals(text.getConversationId(), video.getConversationId());
    }

    // ---- Helpers (set-up code shared by the tests) -------------------------------------------------------

    // A new sitter id every time, so one test's bookings never clash with another's on the sitter's calendar.
    private static Actor newSitter() {
        return Actor.sitter("sitter-" + UUID.randomUUID());
    }

    // Mei requests a stay 10 days from now. The booking starts out Pending.
    private Booking newBooking(Actor sitter) {
        LocalDate start = LocalDate.now(HongKong.ZONE).plusDays(10);
        return bookings.request(OWNER, sitter.userId(), "Bao", start, start.plusDays(2), RATE, Instant.now());
    }

    // Takes a booking all the way to In progress: accept, pay, then check in once the stay's first day has come.
    private Booking inProgress(Actor sitter) {
        Booking booking = newBooking(sitter);
        bookings.act(booking.id(), sitter, BookingAction.ACCEPT, null, Instant.now());
        bookings.act(booking.id(), OWNER, BookingAction.PAY, PaymentMethod.CARD, Instant.now());
        // We pass a "now" that is after the stay starts, instead of really waiting ten days.
        Instant stayStarted = HongKong.startOf(booking.startDate()).plusSeconds(3600);
        bookings.act(booking.id(), sitter, BookingAction.CHECK_IN, null, stayStarted);
        return booking;
    }

    // In progress, then the sitter checks out: the booking is Completed.
    private Booking completed(Actor sitter) {
        Booking booking = inProgress(sitter);
        Instant stayStarted = HongKong.startOf(booking.startDate()).plusSeconds(7200);
        bookings.act(booking.id(), sitter, BookingAction.CHECK_OUT, null, stayStarted);
        return booking;
    }
}