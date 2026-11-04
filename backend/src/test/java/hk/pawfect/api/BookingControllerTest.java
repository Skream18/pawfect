package hk.pawfect.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import hk.pawfect.config.DemoClock;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Money;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs against H2 (application-test.yml). Each test uses its own sitter so the shared database doesn't make them clash. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingControllerTest {

    private static final String OWNER = "OWNER:mei";
    private static final Money RATE = Money.hkd(45_000);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private DemoClock clock;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate directoryFixtures;

    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());

    @AfterEach
    void resetClock() {
        clock.setOffsetMs(0);
    }

    @Test
    void walksABookingFromRequestToCheckOut() throws Exception {
        String sitter = newSitter();
        LocalDate start = today().plusDays(10);
        String id = requestBooking(sitter, start, start.plusDays(2));

        act(id, "accept", sitter).andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(post("/api/bookings/{id}/pay", id)
                        .header(ActorResolver.HEADER, OWNER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new BookingActionRequest(PaymentMethod.CARD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentSummary").value("PAID"));

        moveClockTo(start);
        act(id, "check-in", sitter).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        act(id, "check-out", sitter)
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.transactions[1].kind").value("SITTER_PAYOUT"))
                .andExpect(jsonPath("$.transactions[1].status").value("SUCCEEDED"));

        mvc.perform(post("/api/bookings/{id}/review", id).header(ActorResolver.HEADER, OWNER).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowedActions", hasSize(0)));
    }

    @Test
    void pricesTheStayAtTheSittersOwnRate() throws Exception {
        LocalDate start = today().plusDays(3);
        mvc.perform(get("/api/bookings/quote")
                        .param("sitterId", newSitter())
                        .param("startDate", start.toString())
                        .param("endDate", start.plusDays(2).toString())
                        .param("nightlyRateMinor", "45000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nights").value(2))
                .andExpect(jsonPath("$.subtotal.amountMinor").value(90_000))
                .andExpect(jsonPath("$.total.amountMinor").value(100_800));
    }

    @Test
    void blockedNightsAreRefusedWithTheRangeTheScreenNeeds() throws Exception {
        String sitter = newSitter();
        LocalDate start = today().plusDays(20);
        block(sitter, start.plusDays(1)).andExpect(status().isOk());
        block(sitter, start.plusDays(2)).andExpect(status().isOk());

        mvc.perform(get("/api/bookings/quote")
                        .param("sitterId", sitter.substring("SITTER:".length()))
                        .param("startDate", start.toString())
                        .param("endDate", start.plusDays(4).toString())
                        .param("nightlyRateMinor", "45000"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SITTER_UNAVAILABLE"))
                .andExpect(jsonPath("$.from").value(start.plusDays(1).toString()))
                .andExpect(jsonPath("$.to").value(start.plusDays(2).toString()));

        mvc.perform(get("/api/calendar/unavailable-dates").header(ActorResolver.HEADER, sitter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void movingTheDemoClockPastTheReplyDeadlineExpiresTheRequest() throws Exception {
        String sitter = newSitter();
        String id = requestBooking(sitter, today().plusDays(5), today().plusDays(7));

        mvc.perform(put("/api/demo/clock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"offsetMs\":" + Duration.ofHours(25).toMillis() + "}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/bookings/{id}", id).header(ActorResolver.HEADER, OWNER))
                .andExpect(jsonPath("$.status").value("EXPIRED"));
    }

    @Test
    void decliningThenAcceptingTheSameBookingIsConflict() throws Exception {
        String sitter = newSitter();
        String id = requestBooking(sitter, today().plusDays(5), today().plusDays(7));

        act(id, "decline", sitter).andExpect(jsonPath("$.status").value("DECLINED"));
        mvc.perform(post("/api/bookings/{id}/accept", id).header(ActorResolver.HEADER, sitter))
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
    void listsTheOwnersBookings() throws Exception {
        requestBooking(newSitter(), today().plusDays(15), today().plusDays(16));

        mvc.perform(get("/api/bookings").header(ActorResolver.HEADER, OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    private static LocalDate today() {
        return LocalDate.now(HongKong.ZONE);
    }

    private static String newSitter() {
        return "SITTER:sitter-" + UUID.randomUUID();
    }

    private void moveClockTo(LocalDate day) {
        clock.setOffsetMs(Duration.between(clock.instant(), HongKong.startOf(day).plusSeconds(3600)).toMillis());
    }

    private ResultActions act(String id, String action, String sitter) throws Exception {
        return mvc.perform(post("/api/bookings/{id}/" + action, id).header(ActorResolver.HEADER, sitter))
                .andExpect(status().isOk());
    }

    private ResultActions block(String sitter, LocalDate date) throws Exception {
        return mvc.perform(put("/api/calendar/unavailable-dates/{date}", date)
                .header(ActorResolver.HEADER, sitter)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("unavailable", true))));
    }

    private String requestBooking(String sitter, LocalDate start, LocalDate end) throws Exception {
        String sitterId = sitter.startsWith("SITTER:") ? sitter.substring("SITTER:".length()) : sitter;
        directoryFixtures.update("insert into pf_directory_accounts(id,name,role) select 'mei','Mei Lam','OWNER' where not exists (select 1 from pf_directory_accounts where id='mei')");
        directoryFixtures.update("insert into pf_directory_accounts(id,name,role) select ?,?,'SITTER' where not exists (select 1 from pf_directory_accounts where id=?)",sitterId,sitterId,sitterId);
        String body = json.writeValueAsString(new BookingCreateRequest(sitterId, "Bao", start, end, RATE));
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
