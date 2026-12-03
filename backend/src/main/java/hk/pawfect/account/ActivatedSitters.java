package hk.pawfect.account;

import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountRepository;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.ForbiddenException;
import hk.pawfect.shared.Role;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Create/Update Sitter Profile and Submit Verification Documents both require an activated sitter account.
 *
 * <p>Accounts live in two places: the seeded demo accounts ({@code accounts}) and the people who registered through
 * the auth module ({@code auth_user_accounts}). A sitter in either one passes. People who signed up in the browser's
 * demo sign-in exist in neither, so with {@code pawfect.accounts.create-missing-sitters} on (the default outside
 * tests) the first such request creates their activated sitter account. A disabled or non-sitter account is still
 * refused.
 */
@Component
public class ActivatedSitters {

    public static final String REQUIRED = "No activated sitter account for this user";
    static final String CREATED_HASH = "created-on-first-use";

    private final AccountRepository accounts;
    private final Optional<UserAccountRepository> registered;
    private final boolean createMissing;

    /** Only the seeded accounts, and nothing created: what the unit tests use. */
    public ActivatedSitters(AccountRepository accounts) {
        this(accounts, Optional.empty(), false);
    }

    @Autowired
    public ActivatedSitters(AccountRepository accounts, Optional<UserAccountRepository> registered,
                            @Value("${pawfect.accounts.create-missing-sitters:true}") boolean createMissing) {
        this.accounts = accounts;
        this.registered = registered;
        this.createMissing = createMissing;
    }

    public Account require(Actor actor) {
        if (actor.role() != Role.SITTER) {
            throw new ForbiddenException("Only a pet sitter can do that");
        }
        Optional<Account> seeded = accounts.findById(actor.userId());
        if (seeded.isPresent()) {
            return seeded.filter(found -> found.activated() && found.role() == Role.SITTER)
                    .orElseThrow(() -> new ForbiddenException(REQUIRED));
        }
        Optional<UserAccount> signedUp = registered.flatMap(users -> users.findById(actor.userId()));
        if (signedUp.isPresent()) {
            UserAccount user = signedUp.get();
            if (!user.isEnabled() || user.getRole() != Role.SITTER) throw new ForbiddenException(REQUIRED);
            return Account.activated(user.getId(), user.getEmail(), nameOf(user.getDisplayName(), user.getId()),
                    Role.SITTER, CREATED_HASH);
        }
        if (!createMissing) throw new ForbiddenException(REQUIRED);
        return accounts.save(Account.activated(actor.userId(), actor.userId() + "@users.pawfect.hk", actor.userId(),
                Role.SITTER, CREATED_HASH));
    }

    private static String nameOf(String displayName, String id) {
        return displayName == null || displayName.isBlank() ? id : displayName;
    }
}
