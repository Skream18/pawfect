package hk.pawfect.auth.command;

/**
 * Commands of the User Authentication Module (sign-up, log-in, password update, token refresh). Following the report's
 * Single Responsibility design (section 4.2.3), each group of users or module has its own command interface; other
 * modules can add their own, such as PetOwnerCommand or AdministratorCommand, and run them through the same
 * {@link Invoker}.
 */
public interface AuthCommand<R> extends Command<R> {
}
