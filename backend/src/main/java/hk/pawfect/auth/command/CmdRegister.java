package hk.pawfect.auth.command;

import hk.pawfect.auth.user.UserAccount;

/** Command to register a new Pet Owner or Pet Sitter (report 5.1.1). */
public class CmdRegister implements AuthCommand<UserAccount> {

    private final UserController userController;
    private final String ticket;
    private final String name;
    private final String password;

    public CmdRegister(UserController userController, String ticket, String name, String password) {
        this.userController = userController;
        this.ticket = ticket;
        this.name = name;
        this.password = password;
    }

    @Override
    public UserAccount execute() {
        return userController.register(ticket, name, password);
    }
}
