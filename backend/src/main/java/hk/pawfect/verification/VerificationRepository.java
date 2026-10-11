package hk.pawfect.verification;

import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory store until a database is added. */
@Repository
public class VerificationRepository {

    private final Map<String, VerificationApplication> applications = new ConcurrentHashMap<>();

    public VerificationApplication save(VerificationApplication application) {
        applications.put(application.id(), application);
        return application;
    }

    public Optional<VerificationApplication> findById(String id) {
        return Optional.ofNullable(applications.get(id));
    }

    public List<VerificationApplication> findAll() {
        return applications.values().stream()
                .sorted(Comparator.comparing(VerificationApplication::submittedAt))
                .toList();
    }
}
