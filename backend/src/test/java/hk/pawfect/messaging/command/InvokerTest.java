package hk.pawfect.messaging.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class InvokerTest {

    // TC-MSG-31: the invoker runs the command and returns what the command returns.
    @Test
    void invokerReturnsTheCommandsResult() {
        Invoker invoker = new Invoker();

        String result = invoker.execute(() -> "done");

        assertEquals("done", result);
        assertEquals(1, invoker.history().size());
    }

    // TC-MSG-32: a command that fails passes its exception through unchanged and is not recorded.
    @Test
    void failingCommandThrowsAndIsNotRecorded() {
        Invoker invoker = new Invoker();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> invoker.execute(() -> { throw new IllegalStateException("boom"); }));

        assertEquals("boom", error.getMessage());
        assertTrue(invoker.history().isEmpty());
    }

    // TC-MSG-33: boundary test: only the most recent MAX_HISTORY commands are kept.
    @Test
    void historyKeepsOnlyTheMostRecentCommands() {
        Invoker invoker = new Invoker();

        for (int i = 0; i < Invoker.MAX_HISTORY + 5; i++) {
            invoker.execute(() -> "x");
        }

        assertEquals(Invoker.MAX_HISTORY, invoker.history().size());
    }
}