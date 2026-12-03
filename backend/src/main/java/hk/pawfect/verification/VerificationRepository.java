package hk.pawfect.verification;

import java.util.List;
import java.util.Optional;

public interface VerificationRepository {

    VerificationApplication save(VerificationApplication application);

    Optional<VerificationApplication> findById(String id);

    List<VerificationApplication> findAll();

    List<VerificationApplication> findBySitter(String sitterId);

    /** Whether the sitter has applied at all. Loading whole applications, uploaded files included, just to ask is slow. */
    default boolean existsBySitter(String sitterId) {
        return !findBySitter(sitterId).isEmpty();
    }

    /** Ids of the sitters whose application was approved: the ones owners may find. */
    default List<String> findApprovedSitterIds() {
        return findAll().stream().filter(VerificationApplication::approved).map(VerificationApplication::sitterId)
                .distinct().toList();
    }
}
