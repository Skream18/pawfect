package hk.pawfect.messaging;

import java.time.Clock;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import hk.pawfect.api.ActorResolver;
import hk.pawfect.messaging.command.CmdSendMediaMessage;
import hk.pawfect.messaging.command.CmdSendTextMessage;
import hk.pawfect.messaging.command.Invoker;
import hk.pawfect.messaging.notification.NotificationService;
import hk.pawfect.messaging.persistence.Message;
import hk.pawfect.shared.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;

/**
 * The web endpoints for booking chat (report 3.4.1 Send Text Message, 3.4.4 View Chat History).
 * The controller only translates HTTP to and from Java: it does no checking of its own.
 */
// @RestController: methods return data (turned into JSON), not web pages.
@RestController
// Every URL in this class starts with /api/bookings/{id}/messages. {id} is the booking id.
@RequestMapping("/api/bookings/{bookingId}/messages")
public class MessageController {

    private final MessageService messages;

    // Turns the "X-Pawfect-Actor: OWNER:mei" header into an Actor (temporary stand-in for real sign-in).
    private final ActorResolver actors;

    // The app clock. The same DemoClock bean BookingController uses, so "Skip 24 hours" affects messages too.
    private final Clock clock;

    // refactor: runs the commands the controller creates (the Invoker in the Command pattern).
    private final Invoker invoker;

    private final NotificationService notifications;

    public MessageController(MessageService messages, NotificationService notifications, ActorResolver actors, Clock clock, Invoker invoker) {
        this.messages = messages;
        this.notifications = notifications;
        this.actors = actors;
        this.clock = clock;
        this.invoker = invoker;
    }

    // GET /api/bookings/{bookingId}/messages  -> the whole chat, oldest first.
    @GetMapping
    @Operation(operationId = "listBookingMessages", summary = "View Chat History for one booking")
    public List<MessageView> list(
            @PathVariable String bookingId,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        // Who is asking?
        Actor actor = actors.parse(actorHeader);
        // Ask the service, then convert each stored message to its API form.
        return messages.history(actor, bookingId).stream().map(MessageView::of).toList();
    }

    // POST /api/bookings/{bookingId}/messages with body {"text": "..."}  -> the saved message.
    @PostMapping
    @Operation(operationId = "sendBookingMessage", summary = "Send Text Message")
    public MessageView send(
            @PathVariable String bookingId,
            @RequestBody MessageCreateRequest request,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        // clock.instant() is "now" for this app (real time plus any demo offset).
        Message saved = invoker.execute(
            new CmdSendTextMessage(messages, notifications, actor, bookingId, request.text(), clock.instant()));
        return MessageView.of(saved);
    }

    // POST /api/bookings/{bookingId}/messages/media with body {"fileType": "PHOTO", "files": [...], "durationSeconds": 12}
    // -> the saved message. No file is uploaded: the files are only labels and sizes.
    @PostMapping("/media")
    @Operation(operationId = "sendBookingMediaMessage", summary = "Send Photo or Video Message")
    public MessageView sendMedia(
            @PathVariable String bookingId,
            @RequestBody MediaMessageCreateRequest request,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Message saved = invoker.execute(new CmdSendMediaMessage(messages, notifications, actor, bookingId,
                request.fileType(), request.files(), request.durationSeconds(), clock.instant()));
        return MessageView.of(saved);
    }
}