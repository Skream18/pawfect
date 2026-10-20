package hk.pawfect.api;

import hk.pawfect.booking.BookingService;
import hk.pawfect.shared.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;

/** View Transaction History (report §3.6.6). */
@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final BookingService bookings;
    private final ActorResolver actors;

    public TransactionController(BookingService bookings, ActorResolver actors) {
        this.bookings = bookings;
        this.actors = actors;
    }

    @GetMapping
    @Operation(operationId = "listTransactions", summary = "Transactions on bookings the requesting user is part of")
    public List<TransactionView> list(
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        return bookings.visibleTo(actor).stream()
                .flatMap(b -> b.transactions().stream().map(t -> TransactionView.of(b.id(), t)))
                .sorted(Comparator.comparing(TransactionView::createdAt).reversed())
                .toList();
    }
}
