package hk.pawfect.review.account;
import hk.pawfect.review.persistence.AccountRepository;
import hk.pawfect.review.api.ReviewProblem;

import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Role;
import org.springframework.stereotype.Service;
@Service
public class AccountStatus {
    private final AccountRepository accounts;
    public AccountStatus(AccountRepository accounts) { this.accounts=accounts; }
    public boolean suspended(String id) { return accounts.findById(id).map(a -> a.suspended).orElse(false); }
    public void requireActive(Actor actor) { if (suspended(actor.userId())) throw ReviewProblem.forbidden("Your account is suspended. Contact Pawfect support."); }
    public void requireAdmin(Actor actor) {
        requireActive(actor);
        if (actor.role()!=Role.ADMIN) throw ReviewProblem.forbidden("Only admins may investigate reports.");
    }
}
