package hk.pawfect.auth.command;

import hk.pawfect.auth.user.UserAccount;

/** Command to set a new password after the emailed verification code was entered (report 5.1.3). */
public class CmdUpdatePassword implements AuthCommand<UserAccount> {

    private final UserController userController;
    private final String ticket;
    private final String newPassword;

    public CmdUpdatePassword(UserController userController, String ticket, String newPassword) {
        this.userController = userController;
        this.ticket = ticket;
        this.newPassword = newPassword;
    }

    @Override
    public UserAccount execute() {
        return userController.setPassword(ticket, newPassword);
    }
}
