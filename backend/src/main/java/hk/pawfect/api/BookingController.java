package hk.pawfect.api;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.review.CmdSubmitReview;
import hk.pawfect.review.review.ReviewProblem;
import hk.pawfect.review.review.ReviewViews;


import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingAction;
import hk.pawfect.booking.BookingQuote;
import hk.pawfect.booking.BookingService;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Money;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookings;
    private final ActorResolver actors;
    private final Clock clock;
    private final hk.pawfect.review.review.CmdSubmitReview submitReview;
    private final hk.pawfect.review.account.AccountStatus accountStatus;

    public BookingController(BookingService bookings, ActorResolver actors, Clock clock, hk.pawfect.review.review.CmdSubmitReview submitReview, hk.pawfect.review.account.AccountStatus accountStatus) {
        this.bookings = bookings;
        this.actors = actors;
        this.clock = clock;
        this.submitReview = submitReview;
        this.accountStatus = accountStatus;
    }

    @GetMapping
    @Operation(operationId = "listBookings", summary = "Bookings the requesting user is part of")
    public List<BookingView> list(
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        return views(bookings.list(actor), actor);
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getBooking")
    public BookingView get(
            @PathVariable String id,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        return views(bookings.show(id, actor), actor).getFirst();
    }

    @GetMapping("/quote")
    @Operation(operationId = "quoteBooking", summary = "Price preview before sending a request; 409 if the sitter isn't free")
    public BookingQuoteView quote(
            @RequestParam String sitterId,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate,
            @RequestParam long nightlyRateMinor) {
        BookingQuote q = bookings.quote(sitterId, startDate, endDate, Money.hkd(nightlyRateMinor), clock.instant());
        return new BookingQuoteView(q.nights(), q.subtotal(), q.serviceFee(), q.total());
    }

    @PostMapping
    @Operation(operationId = "requestBooking", summary = "Send Booking Request")
    public BookingView requestBooking(
            @RequestBody BookingCreateRequest request,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        if (accountStatus.suspended(request.sitterId())) throw hk.pawfect.review.review.ReviewProblem.conflict("This sitter is currently unavailable.");
        Booking booking = bookings.request(actor, request.sitterId(), request.pets(), request.startDate(),
                request.endDate(), request.nightlyRate(), clock.instant());
        return BookingView.of(booking, actor, clock.instant(), List.of());
    }

    @PostMapping("/{id}/accept")
    @Operation(operationId = "acceptBooking", summary = "Respond to Booking Request: accept")
    public BookingView accept(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, BookingAction.ACCEPT, null);
    }

    @PostMapping("/{id}/decline")
    @Operation(operationId = "declineBooking", summary = "Respond to Booking Request: decline")
    public BookingView decline(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, BookingAction.DECLINE, null);
    }

    @PostMapping("/{id}/cancel")
    @Operation(operationId = "cancelBooking")
    public BookingView cancel(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, BookingAction.CANCEL, null);
    }

    @PostMapping("/{id}/pay")
    @Operation(operationId = "payForBooking", summary = "Pay for booking; settles straight away until a real provider is integrated")
    public BookingView pay(
            @PathVariable String id,
            @RequestBody BookingActionRequest request,
            @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, BookingAction.PAY, request);
    }

    @PostMapping("/{id}/check-in")
    @Operation(operationId = "checkInBooking")
    public BookingView checkIn(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, BookingAction.CHECK_IN, null);
    }

    @PostMapping("/{id}/check-out")
    @Operation(operationId = "checkOutBooking")
    public BookingView checkOut(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        return act(id, actorHeader, BookingAction.CHECK_OUT, null);
    }

    @PostMapping("/{id}/review")
    @Operation(operationId = "submitBookingReview", summary = "Permanently submit the owner review for a completed booking")
    public BookingView review(@PathVariable String id, @RequestHeader(ActorResolver.HEADER) String actorHeader, @RequestBody hk.pawfect.review.review.ReviewViews.ReviewRequest input) {
        Actor actor=actors.parse(actorHeader);
        Booking booking=submitReview.execute(actor,id,input);
        return BookingView.of(booking,actor,clock.instant(),List.of());
    }

    private BookingView act(String id, String actorHeader, BookingAction action, BookingActionRequest request) {
        Actor actor = actors.parse(actorHeader);
        Booking booking = bookings.act(id, actor, action, request == null ? null : request.method(), clock.instant());
        return BookingView.of(booking, actor, clock.instant(), List.of());
    }

    private List<BookingView> views(BookingService.Shown shown, Actor actor) {
        Instant now = clock.instant();
        return shown.bookings().stream().map(b -> BookingView.of(b, actor, now, shown.calendarOf(b))).toList();
    }
}
