package hk.pawfect.auth.command;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * The Invoker of the Command pattern (report sections 4.3.3 and 5.1): every request from Pet Owners, Pet Sitters and
 * Admins is handed to the invoker, which runs the matching command and keeps a list of the commands it has run.
 * Callers never call the {@link UserController} directly.
 *
 * <p>Singleton: Spring creates exactly one instance, and {@link #getInstance()} gives code outside Spring the same
 * instance, so there is a single point of command dispatch in the system.
 */
@Component
public class Invoker {

    private static final Logger log = LoggerFactory.getLogger(Invoker.class);
    private static final int HISTORY_SIZE = 100;
    private static volatile Invoker instance;

    /** Names and times of the most recent commands; never their arguments, which can hold passwords. */
    private final Deque<String> history = new ArrayDeque<>();

    Invoker() {
        instance = this;
    }

    /** The single Invoker of the running application. */
    public static Invoker getInstance() {
        Invoker current = instance;
        if (current == null) throw new IllegalStateException("The application has not started yet");
        return current;
    }

    public <R> R execute(Command<R> command) {
        String name = command.getClass().getSimpleName();
        log.debug("Invoking {}", name);
        record(name);
        return command.execute();
    }

    /** The commands run so far, oldest first (at most the last 100). */
    public synchronized List<String> getHistory() {
        return List.copyOf(history);
    }

    private synchronized void record(String commandName) {
        if (history.size() == HISTORY_SIZE) history.removeFirst();
        history.addLast(Instant.now() + " " + commandName);
    }
}
