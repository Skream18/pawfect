package hk.pawfect.messaging.command;

import java.time.Instant;

import hk.pawfect.messaging.MessageService;
import hk.pawfect.messaging.persistence.TextMessage;
import hk.pawfect.shared.Actor;

public class CmdSendTextMessage implements Command<TextMessage> {

    private final MessageService receiver;
    private final Actor sender;
    private final String bookingId;
    private final String text;
    private final Instant now;

    public CmdSendTextMessage(MessageService receiver, Actor sender, String bookingId, String text, Instant now) {
        this.receiver = receiver;
        this.sender = sender;
        this.bookingId = bookingId;
        this.text = text;
        this.now = now;
    }

    @Override
    public TextMessage execute() {
        return receiver.sendText(sender, bookingId, text, now);
    }
}