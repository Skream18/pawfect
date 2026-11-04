package hk.pawfect.verification.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VerificationApplicationJpaRepository extends JpaRepository<VerificationApplicationEntity, String> {

    List<VerificationApplicationEntity> findBySitterId(String sitterId);
}
