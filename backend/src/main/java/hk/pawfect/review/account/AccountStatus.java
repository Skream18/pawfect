package hk.pawfect.review.account;
import hk.pawfect.review.persistence.AccountRepository;
import hk.pawfect.review.api.ReviewProblem;

import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether an account is suspended. Every API request asks, and the database is a long round trip away, so the
 * answer is remembered for a few seconds ({@code pawfect.account-status-cache}; 0 turns it off). A suspension
 * calls {@link #forget} so it takes effect straight away on this server.
 */
@Service
public class AccountStatus {
    private record Remembered(boolean suspended, long expiresAtNanos) {}

    private final AccountRepository accounts;
    private final long ttlNanos;
    private final Map<String, Remembered> remembered = new ConcurrentHashMap<>();

    public AccountStatus(AccountRepository accounts, @Value("${pawfect.account-status-cache:10s}") Duration ttl) {
        this.accounts = accounts;
        this.ttlNanos = ttl.toNanos();
    }

    public boolean suspended(String id) {
        long now = System.nanoTime();
        Remembered known = remembered.get(id);
        if (known != null && now - known.expiresAtNanos < 0) return known.suspended;
        boolean suspended = accounts.findById(id).map(a -> a.suspended).orElse(false);
        if (ttlNanos > 0) remembered.put(id, new Remembered(suspended, now + ttlNanos));
        return suspended;
    }

    /** Drops what is remembered about one account; call it after changing the account's suspension. */
    public void forget(String id) { remembered.remove(id); }

    public void requireActive(Actor actor) { if (suspended(actor.userId())) throw ReviewProblem.forbidden("Your account is suspended. Contact Pawfect support."); }
    public void requireAdmin(Actor actor) {
        requireActive(actor);
        if (actor.role()!=Role.ADMIN) throw ReviewProblem.forbidden("Only admins may investigate reports.");
    }
}
