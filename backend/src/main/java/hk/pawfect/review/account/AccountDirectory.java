package hk.pawfect.review.account;
import hk.pawfect.review.review.ReviewProblem;

import java.util.List;
/** Read-only identity integration seam. DatabaseAccountDirectory reads the existing account table and persisted legacy identities. */
public interface AccountDirectory {
    record Entry(String id, String name, String role, String email) {}
    List<Entry> all();
    default Entry find(String id) { return all().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow(() -> ReviewProblem.missing("Account not found.")); }
}
