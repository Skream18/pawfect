package hk.pawfect.verification;

import java.util.List;
import java.util.Optional;

public interface VerificationRepository {

    VerificationApplication save(VerificationApplication application);

    Optional<VerificationApplication> findById(String id);

    List<VerificationApplication> findAll();

    List<VerificationApplication> findBySitter(String sitterId);
}
