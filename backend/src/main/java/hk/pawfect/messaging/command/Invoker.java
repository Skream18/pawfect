package hk.pawfect.messaging.command;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import org.springframework.stereotype.Component;

// The Invoker from the UML. Spring creates exactly one (a singleton), so there is a single point where commands run.
// It does not know what a command does, only that it can execute it.
@Component("messagingInvoker")
public class Invoker {

    // Keep only the most recent commands, so the list cannot grow forever.
    static final int MAX_HISTORY = 100;

    // The UML's commandList: the names of commands that ran successfully, oldest first.
    private final Deque<String> commandList = new ArrayDeque<>();

    // Runs the command and returns its result. Exceptions pass through unchanged, so the API still answers
    // 400 / 404 / 409 exactly as before. The transaction is started by the receiver's @Transactional method.
    public <R> R execute(Command<R> command) {
        R result = command.execute();
        remember(command);
        return result;
    }

    // A copy of the recorded command names.
    public synchronized List<String> history() {
        return List.copyOf(commandList);
    }

    private synchronized void remember(Command<?> command) {
        if (commandList.size() == MAX_HISTORY) {
            commandList.removeFirst();
        }
        commandList.addLast(command.getClass().getSimpleName());
    }
}