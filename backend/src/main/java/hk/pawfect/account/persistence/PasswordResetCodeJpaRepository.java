package hk.pawfect.account.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PasswordResetCodeJpaRepository extends JpaRepository<PasswordResetCodeEntity, String> {

    List<PasswordResetCodeEntity> findByAccountIdAndConsumedFalseOrderBySentAtDesc(String accountId);
}
