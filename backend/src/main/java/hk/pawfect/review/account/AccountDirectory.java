package hk.pawfect.review.account;
import hk.pawfect.review.api.ReviewProblem;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
/** Read-only identity integration seam. DatabaseAccountDirectory reads the existing account table and persisted legacy identities. */
public interface AccountDirectory {
    record Entry(String id, String name, String role, String email) {}
    List<Entry> all();
    default Entry find(String id) { return all().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow(() -> ReviewProblem.missing("Account not found.")); }
    /** Several accounts at once, by id. Implementations backed by a database should do this in one query. */
    default Map<String, Entry> find(Collection<String> ids) {
        Map<String, Entry> found = new LinkedHashMap<>();
        for (String id : new LinkedHashSet<>(ids)) found.put(id, find(id));
        return found;
    }
}
