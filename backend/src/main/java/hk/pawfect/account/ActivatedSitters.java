package hk.pawfect.account;

import hk.pawfect.shared.Actor;
import hk.pawfect.shared.ForbiddenException;
import hk.pawfect.shared.Role;
import org.springframework.stereotype.Component;

/** Create/Update Sitter Profile and Submit Verification Documents both require an activated sitter account. */
@Component
public class ActivatedSitters {

    public static final String REQUIRED = "No activated sitter account for this user";

    private final AccountRepository accounts;

    public ActivatedSitters(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public Account require(Actor actor) {
        if (actor.role() != Role.SITTER) {
            throw new ForbiddenException("Only a pet sitter can do that");
        }
        Account account = accounts.findById(actor.userId())
                .filter(found -> found.activated() && found.role() == Role.SITTER)
                .orElseThrow(() -> new ForbiddenException(REQUIRED));
        return account;
    }
}
