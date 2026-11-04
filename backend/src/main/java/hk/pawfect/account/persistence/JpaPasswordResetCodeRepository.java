package hk.pawfect.account.persistence;

import hk.pawfect.account.PasswordResetCode;
import hk.pawfect.account.PasswordResetCodeRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public class JpaPasswordResetCodeRepository implements PasswordResetCodeRepository {

    private final PasswordResetCodeJpaRepository jpa;
    private final PasswordResetCodeMapper mapper;

    public JpaPasswordResetCodeRepository(PasswordResetCodeJpaRepository jpa, PasswordResetCodeMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public PasswordResetCode save(PasswordResetCode code) {
        jpa.save(mapper.toEntity(code));
        return code;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PasswordResetCode> findActive(String accountId) {
        return jpa.findByAccountIdAndConsumedFalseOrderBySentAtDesc(accountId).stream()
                .findFirst()
                .map(mapper::toDomain);
    }

    @Override
    @Transactional
    public void invalidateActive(String accountId) {
        for (PasswordResetCodeEntity entity : jpa.findByAccountIdAndConsumedFalseOrderBySentAtDesc(accountId)) {
            entity.setConsumed(true);
            jpa.save(entity);
        }
    }
}
