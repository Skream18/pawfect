package hk.pawfect.messaging.command;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hk.pawfect.messaging.MessageService;
import hk.pawfect.messaging.notification.NotificationService;
import hk.pawfect.messaging.persistence.TextMessage;
import hk.pawfect.shared.Actor;

class CmdSendTextMessageTest {

    private final MessageService messages = mock(MessageService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final Instant now = Instant.now();
    private final Actor owner = Actor.owner("mei");
    private final TextMessage saved = new TextMessage("m1", "b1", "c1", "mei", "wing", "Hello", now);

    private CmdSendTextMessage command() {
        return new CmdSendTextMessage(messages, notifications, owner, "b1", "Hello", now);
    }

    // TC-MSG-59: after the message is saved, the receiver's notification is created for that same message.
    @Test
    void notifiesAfterTheMessageIsSaved() {
        when(messages.sendText(owner, "b1", "Hello", now)).thenReturn(saved);

        TextMessage result = command().execute();

        assertSame(saved, result);
        verify(notifications).onMessageReceived(saved);
    }

    // TC-MSG-60: if the notification fails, the send still succeeds and returns the saved message.
    @Test
    void notificationFailureDoesNotFailTheSend() {
        when(messages.sendText(owner, "b1", "Hello", now)).thenReturn(saved);
        doThrow(new IllegalStateException("db down")).when(notifications).onMessageReceived(any());

        TextMessage result = command().execute();

        assertSame(saved, result);
    }

    // TC-MSG-61: if the message is rejected, no notification is created.
    @Test
    void rejectedMessageCreatesNoNotification() {
        when(messages.sendText(owner, "b1", "Hello", now))
                .thenThrow(new IllegalArgumentException("Write a message first."));

        assertThrows(IllegalArgumentException.class, () -> command().execute());

        verify(notifications, never()).onMessageReceived(any());
    }
}