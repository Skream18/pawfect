package hk.pawfect.auth.command;

import hk.pawfect.auth.provider.AuthResult;

/** Command to give a signed-in user a fresh access token before the current one expires (report 4.2.4, refreshToken). */
public class CmdRefreshToken implements AuthCommand<AuthResult> {

    private final UserController userController;
    private final String userId;

    public CmdRefreshToken(UserController userController, String userId) {
        this.userController = userController;
        this.userId = userId;
    }

    @Override
    public AuthResult execute() {
        return userController.refreshToken(userId);
    }
}
