package hk.pawfect.auth.command;

/**
 * Command pattern (report section 5.1): one user request packed as an object. The {@link Invoker} runs it by
 * calling {@link #execute()}; the command itself only forwards the request to the {@link UserController}.
 *
 * @param <R> what the request returns, e.g. the signed-in account
 */
public interface Command<R> {

    R execute();
}
