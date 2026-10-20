package hk.pawfect.api;

import hk.pawfect.booking.SitterCalendar;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** The signed-in sitter's own blocked days (§2.4.3). */
@RestController
@RequestMapping("/api/calendar/unavailable-dates")
public class CalendarController {

    public record UnavailableDateRequest(@Schema(requiredMode = REQUIRED) boolean unavailable) {
    }

    private final SitterCalendar calendar;
    private final ActorResolver actors;
    private final Clock clock;

    public CalendarController(SitterCalendar calendar, ActorResolver actors, Clock clock) {
        this.calendar = calendar;
        this.actors = actors;
        this.clock = clock;
    }

    @GetMapping
    @Operation(operationId = "listUnavailableDates")
    public List<LocalDate> list(
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return calendar.unavailableDates(actors.parse(actorHeader));
    }

    @PutMapping("/{date}")
    @Operation(operationId = "setDateUnavailable", summary = "Blocks or frees one night; returns every blocked day")
    public List<LocalDate> set(
            @PathVariable LocalDate date,
            @RequestBody UnavailableDateRequest request,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return calendar.setUnavailable(actors.parse(actorHeader), date, request.unavailable(), clock.instant());
    }
}
