package hk.pawfect.verification.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VerificationApplicationJpaRepository extends JpaRepository<VerificationApplicationEntity, String> {

    /** One query for the application with its files and checks, not one query for each. */
    @EntityGraph(attributePaths = {"documents", "backgroundChecks"})
    List<VerificationApplicationEntity> findBySitterId(String sitterId);

    boolean existsBySitterId(String sitterId);

    @Override
    @EntityGraph(attributePaths = {"documents", "backgroundChecks"})
    List<VerificationApplicationEntity> findAll();

    @org.springframework.data.jpa.repository.Query(
            "select distinct a.sitterId from VerificationApplicationEntity a where a.status = hk.pawfect.verification.VerificationStatus.APPROVED")
    List<String> findApprovedSitterIds();
}
