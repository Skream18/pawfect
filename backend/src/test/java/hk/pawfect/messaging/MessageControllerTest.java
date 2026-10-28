package hk.pawfect.messaging;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import hk.pawfect.api.ActorResolver;
import hk.pawfect.api.BookingCreateRequest;
import hk.pawfect.messaging.notification.DeliveryStatus;
import hk.pawfect.messaging.notification.NotificationService;
import hk.pawfect.messaging.notification.persistence.MessageNotification;
import hk.pawfect.messaging.notification.persistence.Notification;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Money;

/**
 * Tests of the HTTP layer for booking chat: URLs, JSON shapes and status codes. They go through the real controller,
 * service and (H2) database, like BookingControllerTest does for bookings.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MessageControllerTest {

    // The "who is asking" header values: ROLE:userId.
    private static final String OWNER = "OWNER:mei";
    private static final String OTHER_OWNER = "OWNER:kit";
    private static final Money RATE = Money.hkd(45_000);

    // MockMvc lets a test call the web endpoints without starting a real server.
    @Autowired
    private MockMvc mvc;

    @Autowired
    private NotificationService notifications;

    // Turns Java objects into JSON text for request bodies.
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());

    // TC-MSG-19: POST saves the message and answers with it, including who sent it and its kind.
    @Test
    void postReturnsTheSavedMessage() throws Exception {
        String sitter = newSitter();
        String bookingId = requestBooking(sitter);

        send(bookingId, OWNER, "Hello Wing")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.bookingId").value(bookingId))
                .andExpect(jsonPath("$.fromUserId").value("mei"))
                .andExpect(jsonPath("$.kind").value("TEXT"))
                .andExpect(jsonPath("$.text").value("Hello Wing"))
                .andExpect(jsonPath("$.sentAt").isNotEmpty());
    }

    // TC-MSG-20: GET on a fresh booking is an empty list, not an error.
    @Test
    void getOnNewBookingIsEmptyList() throws Exception {
        String bookingId = requestBooking(newSitter());

        mvc.perform(get("/api/bookings/{id}/messages", bookingId).header(ActorResolver.HEADER, OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // TC-MSG-21: a short conversation comes back in the order it was written, for either party.
    @Test
    void getReturnsTheConversationInOrder() throws Exception {
        String sitter = newSitter();
        String bookingId = requestBooking(sitter);
        send(bookingId, OWNER, "first").andExpect(status().isOk());
        send(bookingId, "SITTER:" + sitter, "second").andExpect(status().isOk());

        // Read it as the sitter, to prove both sides get the whole thread.
        mvc.perform(get("/api/bookings/{id}/messages", bookingId).header(ActorResolver.HEADER, "SITTER:" + sitter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].text").value("first"))
                .andExpect(jsonPath("$[1].text").value("second"))
                .andExpect(jsonPath("$[1].fromUserId").value(sitter));
    }

    // TC-MSG-22: empty text is a 400 with a readable explanation.
    @Test
    void blankTextIsBadRequest() throws Exception {
        String bookingId = requestBooking(newSitter());

        send(bookingId, OWNER, "   ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Write a message first."));
    }

    // TC-MSG-23: someone outside the booking gets 404 for both sending and reading.
    @Test
    void strangerGetsNotFound() throws Exception {
        String bookingId = requestBooking(newSitter());

        send(bookingId, OTHER_OWNER, "hi").andExpect(status().isNotFound());
        mvc.perform(get("/api/bookings/{id}/messages", bookingId).header(ActorResolver.HEADER, OTHER_OWNER))
                .andExpect(status().isNotFound());
    }

    // TC-MSG-24: after the owner cancels, sending is a 409, but the history is still readable (200).
    @Test
    void sendingAfterCancellationIsConflictButReadingStillWorks() throws Exception {
        String bookingId = requestBooking(newSitter());
        send(bookingId, OWNER, "before").andExpect(status().isOk());
        mvc.perform(post("/api/bookings/{id}/cancel", bookingId).header(ActorResolver.HEADER, OWNER))
                .andExpect(status().isOk());

        send(bookingId, OWNER, "after")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Messages are read-only now that this booking has ended."));
        mvc.perform(get("/api/bookings/{id}/messages", bookingId).header(ActorResolver.HEADER, OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    // TC-MSG-25: no "who is asking" header at all is a 400 (same rule as the booking endpoints).
    @Test
    void missingActorHeaderIsBadRequest() throws Exception {
        mvc.perform(get("/api/bookings/{id}/messages", "any-id"))
                .andExpect(status().isBadRequest());
    }

    // TC-MSG-26: a booking that doesn't exist is a 404.
    @Test
    void unknownBookingIsNotFound() throws Exception {
        send("no-such-booking", OWNER, "hi").andExpect(status().isNotFound());
    }

        // TC-MSG-62: sending through the API creates one notification for the receiver (the sitter), pointing at the message.
    @Test
    void sendingAMessageNotifiesTheReceiver() throws Exception {
        String sitter = newSitter();
        String bookingId = requestBooking(sitter);

        String messageId = sendAndGetId(bookingId, OWNER, "Hello Wing");

        List<Notification> forSitter = notifications.notificationsFor(sitter);
        assertEquals(1, forSitter.size());
        MessageNotification notification = assertInstanceOf(MessageNotification.class, forSitter.get(0));
        assertEquals(messageId, notification.getMessageId());
        assertEquals("Hello Wing", notification.getPreview());
        assertEquals(DeliveryStatus.DELIVERED, notification.getDeliveryStatus());
    }

    // TC-MSG-63: the sender is not notified about their own message; the other side is when they reply.
    @Test
    void senderIsNotNotifiedButTheReplyNotifiesTheOwner() throws Exception {
        String sitter = newSitter();
        String bookingId = requestBooking(sitter);

        String first = sendAndGetId(bookingId, OWNER, "first");
        String reply = sendAndGetId(bookingId, "SITTER:" + sitter, "second");

        // "mei" also appears in other tests, so look for these two messages specifically.
        assertTrue(notificationFor("mei", first).isEmpty());
        assertTrue(notificationFor("mei", reply).isPresent());
        assertTrue(notificationFor(sitter, reply).isEmpty());
    }

    // TC-MSG-64: a rejected message (blank text) creates no notification.
    @Test
    void rejectedMessageCreatesNoNotification() throws Exception {
        String sitter = newSitter();
        String bookingId = requestBooking(sitter);

        send(bookingId, OWNER, "   ").andExpect(status().isBadRequest());

        assertTrue(notifications.notificationsFor(sitter).isEmpty());
    }

    // TC-MSG-81: POST media with a photo saves it and answers with its attachments (a photo has no duration).
    @Test
    void postMediaPhotoReturnsTheSavedMessageWithItsAttachments() throws Exception {
        String bookingId = requestBooking(newSitter());

        sendMedia(bookingId, OWNER, photoBody("photo-1.jpg", 250))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.bookingId").value(bookingId))
                .andExpect(jsonPath("$.fromUserId").value("mei"))
                .andExpect(jsonPath("$.kind").value("PHOTO"))
                .andExpect(jsonPath("$.attachments", hasSize(1)))
                .andExpect(jsonPath("$.attachments[0].fileUrl").value("photo-1.jpg"))
                .andExpect(jsonPath("$.attachments[0].fileType").value("PHOTO"))
                .andExpect(jsonPath("$.attachments[0].fileSizeKb").value(250))
                .andExpect(jsonPath("$.durationSeconds").doesNotExist());
    }

    // TC-MSG-82: POST media with a video (sent by the sitter) answers with its attachment and duration.
    @Test
    void postMediaVideoReturnsTheSavedMessageWithItsDuration() throws Exception {
        String sitter = newSitter();
        String bookingId = requestBooking(sitter);

        sendMedia(bookingId, "SITTER:" + sitter, videoBody("clip-1.mp4", 5000, 12))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fromUserId").value(sitter))
                .andExpect(jsonPath("$.kind").value("VIDEO"))
                .andExpect(jsonPath("$.attachments[0].fileUrl").value("clip-1.mp4"))
                .andExpect(jsonPath("$.durationSeconds").value(12));
    }

    // TC-MSG-83: the history returns text, photo and video messages together, in order, with the right shapes.
    @Test
    void historyContainsTextPhotoAndVideoMessages() throws Exception {
        String sitter = newSitter();
        String bookingId = requestBooking(sitter);
        send(bookingId, OWNER, "look").andExpect(status().isOk());
        sendMedia(bookingId, OWNER, photoBody("photo-1.jpg", 250)).andExpect(status().isOk());
        sendMedia(bookingId, "SITTER:" + sitter, videoBody("clip-1.mp4", 5000, 12)).andExpect(status().isOk());

        mvc.perform(get("/api/bookings/{id}/messages", bookingId).header(ActorResolver.HEADER, OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].kind").value("TEXT"))
                .andExpect(jsonPath("$[0].attachments", hasSize(0)))
                .andExpect(jsonPath("$[1].kind").value("PHOTO"))
                .andExpect(jsonPath("$[1].attachments[0].fileUrl").value("photo-1.jpg"))
                .andExpect(jsonPath("$[2].kind").value("VIDEO"))
                .andExpect(jsonPath("$[2].durationSeconds").value(12));
    }

    // TC-MSG-84: bad media is a 400 with a readable explanation.
    @Test
    void badMediaIsBadRequest() throws Exception {
        String bookingId = requestBooking(newSitter());

        sendMedia(bookingId, OWNER, Map.of("fileType", "PHOTO", "files", List.of()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Choose a photo first."));
        sendMedia(bookingId, OWNER, Map.of("files", List.of(Map.of("fileUrl", "p.jpg", "fileSizeKb", 100))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Choose a photo or a video."));
        sendMedia(bookingId, OWNER, photoBody("big.jpg", 20 * 1024 + 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A photo can be at most 20 MB."));
        sendMedia(bookingId, OWNER,
                Map.of("fileType", "VIDEO", "files", List.of(Map.of("fileUrl", "v.mp4", "fileSizeKb", 100))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A video must be longer than 0 seconds."));
    }

    // TC-MSG-85: media follows the same who/when rules as text: a stranger gets 404, and after cancellation it is a 409.
    @Test
    void mediaFollowsTheSameWhoAndWhenRulesAsText() throws Exception {
        String bookingId = requestBooking(newSitter());

        sendMedia(bookingId, OTHER_OWNER, photoBody("p.jpg", 100)).andExpect(status().isNotFound());

        mvc.perform(post("/api/bookings/{id}/cancel", bookingId).header(ActorResolver.HEADER, OWNER))
                .andExpect(status().isOk());
        sendMedia(bookingId, OWNER, photoBody("p.jpg", 100))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Messages are read-only now that this booking has ended."));
    }

    // TC-MSG-86: sending a photo notifies the receiver, and the notification says "Sent a photo".
    @Test
    void sendingAPhotoNotifiesTheReceiver() throws Exception {
        String sitter = newSitter();
        String bookingId = requestBooking(sitter);

        sendMedia(bookingId, OWNER, photoBody("photo-1.jpg", 250)).andExpect(status().isOk());

        List<Notification> forSitter = notifications.notificationsFor(sitter);
        assertEquals(1, forSitter.size());
        MessageNotification notification = assertInstanceOf(MessageNotification.class, forSitter.get(0));
        assertEquals("Sent a photo", notification.getPreview());
        assertEquals(DeliveryStatus.DELIVERED, notification.getDeliveryStatus());
    }

    // ---- Helpers -----------------------------------------------------------------------------------------

    // A new sitter id (without the "SITTER:" prefix) for every test.
    private static String newSitter() {
        return "sitter-" + UUID.randomUUID();
    }

    // POST /api/bookings/{id}/messages as the given actor, with the given text.
    private ResultActions send(String bookingId, String actor, String text) throws Exception {
        return mvc.perform(post("/api/bookings/{id}/messages", bookingId)
                .header(ActorResolver.HEADER, actor)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("text", text))));
    }

    // Creates a Pending booking from Mei to the given sitter through the real booking endpoint; returns its id.
    private String requestBooking(String sitterId) throws Exception {
        LocalDate start = LocalDate.now(HongKong.ZONE).plusDays(12);
        String body = json.writeValueAsString(new BookingCreateRequest(sitterId, "Bao", start, start.plusDays(2), RATE));
        String response = mvc.perform(post("/api/bookings")
                        .header(ActorResolver.HEADER, OWNER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asText();
    }

    // Sends a message and returns the id of the saved message from the JSON answer.
    private String sendAndGetId(String bookingId, String actor, String text) throws Exception {
        String response = send(bookingId, actor, text)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asText();
    }

    // The notification a user got for one specific message, if any.
    private Optional<Notification> notificationFor(String userId, String messageId) {
        return notifications.notificationsFor(userId).stream()
                .filter(n -> n instanceof MessageNotification m && messageId.equals(m.getMessageId()))
                .findFirst();
    }

    // POST /api/bookings/{id}/messages/media as the given actor, with the given JSON body.
    private ResultActions sendMedia(String bookingId, String actor, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/bookings/{id}/messages/media", bookingId)
                .header(ActorResolver.HEADER, actor)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    private static Map<String, Object> photoBody(String url, int sizeKb) {
        return Map.of("fileType", "PHOTO", "files", List.of(Map.of("fileUrl", url, "fileSizeKb", sizeKb)));
    }

    private static Map<String, Object> videoBody(String url, int sizeKb, int seconds) {
        return Map.of("fileType", "VIDEO", "files", List.of(Map.of("fileUrl", url, "fileSizeKb", sizeKb)),
                "durationSeconds", seconds);
    }
}