package hk.pawfect.auth.command;

import hk.pawfect.auth.provider.AuthResult;
import hk.pawfect.auth.provider.Credentials;

/**
 * Command to log a Pet Owner, Pet Sitter or Admin in (report 5.1.2): with an email and password, or through a
 * third-party provider such as Google.
 */
public class CmdLogin implements AuthCommand<AuthResult> {

    private final UserController userController;
    private final Credentials credentials;

    public CmdLogin(UserController userController, Credentials credentials) {
        this.userController = userController;
        this.credentials = credentials;
    }

    @Override
    public AuthResult execute() {
        return userController.login(credentials);
    }
}
