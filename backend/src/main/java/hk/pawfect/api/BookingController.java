package hk.pawfect.api;

import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingRepository;
import hk.pawfect.booking.BookingService;
import hk.pawfect.booking.SitterRateLookup;
import hk.pawfect.payment.PricingPolicy;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Money;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookings;
    private final BookingRepository repository;
    private final ActorResolver actors;
    private final SitterRateLookup rates;
    private final PricingPolicy pricing;
    private final Clock clock;

    public BookingController(BookingService bookings, BookingRepository repository, ActorResolver actors,
                             SitterRateLookup rates, PricingPolicy pricing, Clock clock) {
        this.bookings = bookings;
        this.repository = repository;
        this.actors = actors;
        this.rates = rates;
        this.pricing = pricing;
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
        Booking booking = require(id, actor);
        return view(booking, actor, clock.instant());
    }

    @GetMapping("/quote")
    @Operation(operationId = "quoteBooking", summary = "Price preview before sending a request")
    public BookingQuoteView quote(
            @RequestParam String sitterId,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate) {
        Money rate = rates.rateFor(sitterId);
        long nights = ChronoUnit.DAYS.between(startDate, endDate);
        Money subtotal = rate.times(nights);
        Money serviceFee = pricing.serviceFeeOn(subtotal);
        return new BookingQuoteView(nights, subtotal, serviceFee, subtotal.plus(serviceFee));
    }

    @PostMapping
    @Operation(operationId = "requestBooking", summary = "Send Booking Request")
    public BookingView requestBooking(
            @RequestBody BookingCreateRequest request,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        Money rate = rates.rateFor(request.sitterId());
        Booking booking = Booking.request(UUID.randomUUID().toString(), actor.userId(), request.sitterId(),
                request.pets(), request.startDate(), request.endDate(), rate, pricing, now);
        repository.save(booking);
        return view(booking, actor, now);
    }

    @PostMapping("/{id}/accept")
    @Operation(operationId = "acceptBooking", summary = "Respond to Booking Request: accept")
    public BookingView accept(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        Booking booking = require(id, actor);
        bookings.accept(booking, actor, now);
        return view(booking, actor, now);
    }

    @PostMapping("/{id}/decline")
    @Operation(operationId = "declineBooking", summary = "Respond to Booking Request: decline")
    public BookingView decline(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        Booking booking = require(id, actor);
        booking.decline(actor, now);
        repository.save(booking);
        return view(booking, actor, now);
    }

    @PostMapping("/{id}/cancel")
    @Operation(operationId = "cancelBooking")
    public BookingView cancel(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        Booking booking = require(id, actor);
        booking.cancel(actor, now);
        repository.save(booking);
        return view(booking, actor, now);
    }

    @PostMapping("/{id}/pay")
    @Operation(operationId = "payForBooking")
    public BookingView pay(
            @PathVariable String id,
            @RequestBody BookingActionRequest request,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        Booking booking = require(id, actor);
        booking.pay(actor, request.method(), now);
        repository.save(booking);
        return view(booking, actor, now);
    }

    @PostMapping("/{id}/check-in")
    @Operation(operationId = "checkInBooking")
    public BookingView checkIn(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        Booking booking = require(id, actor);
        booking.checkIn(actor, now);
        repository.save(booking);
        return view(booking, actor, now);
    }

    @PostMapping("/{id}/check-out")
    @Operation(operationId = "checkOutBooking")
    public BookingView checkOut(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        Booking booking = require(id, actor);
        booking.checkOut(actor, now);
        repository.save(booking);
        return view(booking, actor, now);
    }

    private Booking require(String id, Actor actor) {
        return repository.findById(id)
                .filter(b -> bookings.visibleTo(b, actor))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No booking " + id));
    }

    private BookingView view(Booking booking, Actor actor, Instant now) {
        return BookingView.of(booking, actor, now, bookings.calendarFor(booking));
    }
}
