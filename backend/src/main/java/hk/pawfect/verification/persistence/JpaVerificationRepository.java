package hk.pawfect.verification.persistence;

import hk.pawfect.verification.VerificationApplication;
import hk.pawfect.verification.VerificationRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
public class JpaVerificationRepository implements VerificationRepository {

    private final VerificationApplicationJpaRepository jpa;
    private final VerificationApplicationMapper mapper;

    public JpaVerificationRepository(VerificationApplicationJpaRepository jpa, VerificationApplicationMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public VerificationApplication save(VerificationApplication application) {
        jpa.save(mapper.toEntity(application));
        return application;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VerificationApplication> findById(String id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationApplication> findAll() {
        return jpa.findAll().stream()
                .map(mapper::toDomain)
                .sorted(Comparator.comparing(VerificationApplication::submittedAt))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationApplication> findBySitter(String sitterId) {
        return jpa.findBySitterId(sitterId).stream()
                .map(mapper::toDomain)
                .sorted(Comparator.comparing(VerificationApplication::submittedAt))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsBySitter(String sitterId) {
        return jpa.existsBySitterId(sitterId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findApprovedSitterIds() {
        return jpa.findApprovedSitterIds();
    }
}
