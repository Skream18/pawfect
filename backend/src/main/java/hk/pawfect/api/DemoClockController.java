package hk.pawfect.api;

import hk.pawfect.booking.BookingService;
import hk.pawfect.config.DemoClock;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** TEMPORARY demo control: keeps this backend's clock in step with the demo bar's "Skip" buttons. */
@RestController
@RequestMapping("/api/demo/clock")
@Profile("!prod")
public class DemoClockController {

    public record DemoClockView(@Schema(requiredMode = REQUIRED, description = "How far ahead of real time, in ms") long offsetMs) {
    }

    private final DemoClock clock;
    private final BookingService bookings;

    public DemoClockController(DemoClock clock, BookingService bookings) {
        this.clock = clock;
        this.bookings = bookings;
    }

    @GetMapping
    @Operation(operationId = "getDemoClock")
    public DemoClockView get() {
        return new DemoClockView(clock.offsetMs());
    }

    /** Sets the offset, then applies any deadline that has now passed, like the scheduled job would. */
    @PutMapping
    @Operation(operationId = "setDemoClock")
    public DemoClockView set(@RequestBody DemoClockView body) {
        clock.setOffsetMs(Math.max(0, body.offsetMs()));
        bookings.applyTimeouts(clock.instant());
        return get();
    }
}
