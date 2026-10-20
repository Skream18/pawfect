package hk.pawfect.messaging;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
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
}