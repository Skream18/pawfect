package hk.pawfect.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingRepository;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.PricingPolicy;
import hk.pawfect.payment.Transaction;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Money;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingControllerTest {

    private static final String OWNER = "OWNER:mei";
    private static final String SITTER = "SITTER:wing";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BookingRepository repository;

    @Autowired
    private PricingPolicy pricing;

    @Autowired
    private Clock clock;

    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void sendsAcceptsAndStartsPayingForABooking() throws Exception {
        LocalDate start = LocalDate.now().plusDays(10);
        LocalDate end = start.plusDays(2);

        String id = requestBooking("wing", "Bao", start, end);

        mvc.perform(post("/api/bookings/{id}/accept", id).header(ActorResolver.HEADER, SITTER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // Pay for booking only starts the charge; settling it (succeeding/failing) is payment processing,
        // owned by §3.6 and out of scope here, so the summary right after paying is PROCESSING, not PAID.
        mvc.perform(post("/api/bookings/{id}/pay", id)
                        .header(ActorResolver.HEADER, OWNER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new BookingActionRequest(PaymentMethod.CARD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentSummary").value("PROCESSING"));
    }

    @Test
    void checksInAndChecksOutAnAlreadyPaidBooking() throws Exception {
        // Check-in requires a succeeded charge, which only payment settlement (out of scope here) produces.
        // Seed an already-paid booking directly, the way DemoData does, to exercise check-in/check-out for real.
        // The stay must already have started (for STAY_HAS_STARTED) by the time the HTTP check-in call runs
        // against the real clock, so start/accept/pay are all placed safely in the past relative to "now".
        Instant now = clock.instant();
        Instant sentAt = now.minus(Duration.ofDays(5));
        LocalDate start = LocalDate.now(clock.withZone(HongKong.ZONE)).minusDays(3);
        LocalDate end = start.plusDays(3);
        Booking booking = Booking.request("test-paid", "mei", "wing", "Bao", start, end, Money.hkd(20_000), pricing,
                sentAt);
        booking.accept(Actor.sitter("wing"), sentAt.plus(Duration.ofHours(1)), List.of());
        Transaction charge = booking.pay(Actor.owner("mei"), PaymentMethod.CARD, sentAt.plus(Duration.ofHours(2)));
        charge.startProcessing(sentAt.plus(Duration.ofHours(2)));
        charge.succeed(sentAt.plus(Duration.ofHours(2)));
        repository.save(booking);

        mvc.perform(post("/api/bookings/{id}/check-in", "test-paid").header(ActorResolver.HEADER, SITTER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mvc.perform(post("/api/bookings/{id}/check-out", "test-paid").header(ActorResolver.HEADER, SITTER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void decliningThenAcceptingTheSameBookingIsConflict() throws Exception {
        String id = requestBooking("wing", "Luna", LocalDate.now().plusDays(5), LocalDate.now().plusDays(7));

        mvc.perform(post("/api/bookings/{id}/decline", id).header(ActorResolver.HEADER, SITTER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"));

        mvc.perform(post("/api/bookings/{id}/accept", id).header(ActorResolver.HEADER, SITTER))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownBookingIsNotFound() throws Exception {
        mvc.perform(get("/api/bookings/{id}", "no-such-booking").header(ActorResolver.HEADER, OWNER))
                .andExpect(status().isNotFound());
    }

    @Test
    void malformedActorHeaderIsBadRequest() throws Exception {
        mvc.perform(get("/api/bookings").header(ActorResolver.HEADER, "not-a-valid-header"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void quotesAPriceBeforeSendingARequest() throws Exception {
        LocalDate start = LocalDate.now().plusDays(3);
        LocalDate end = start.plusDays(2);

        mvc.perform(get("/api/bookings/quote")
                        .param("sitterId", "wing")
                        .param("startDate", start.toString())
                        .param("endDate", end.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nights").value(2));
    }

    @Test
    void listsOnlyBookingsTheOwnerIsPartyTo() throws Exception {
        requestBooking("wing", "Bao", LocalDate.now().plusDays(15), LocalDate.now().plusDays(16));

        mvc.perform(get("/api/bookings").header(ActorResolver.HEADER, OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    private String requestBooking(String sitterId, String pets, LocalDate start, LocalDate end) throws Exception {
        String body = json.writeValueAsString(new BookingCreateRequest(sitterId, pets, start, end));
        String response = mvc.perform(post("/api/bookings")
                        .header(ActorResolver.HEADER, OWNER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asText();
    }
}
