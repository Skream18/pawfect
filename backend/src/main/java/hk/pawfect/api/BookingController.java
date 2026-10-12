package hk.pawfect.api;

import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingRepository;
import hk.pawfect.booking.BookingService;
import hk.pawfect.shared.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookings;
    private final BookingRepository repository;
    private final ActorResolver actors;
    private final Clock clock;

    public BookingController(BookingService bookings, BookingRepository repository, ActorResolver actors, Clock clock) {
        this.bookings = bookings;
        this.repository = repository;
        this.actors = actors;
        this.clock = clock;
    }

    @GetMapping
    @Operation(operationId = "listBookings", summary = "Bookings the requesting user is part of")
    public List<BookingView> list(
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        return bookings.visibleTo(actor).stream().map(b -> view(b, actor, now)).toList();
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getBooking")
    public BookingView get(
            @PathVariable String id,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Booking booking = repository.findById(id)
                .filter(b -> bookings.visibleTo(actor).contains(b))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No booking " + id));
        return view(booking, actor, clock.instant());
    }

    private BookingView view(Booking booking, Actor actor, Instant now) {
        return BookingView.of(booking, actor, now, bookings.calendarFor(booking));
    }
}
