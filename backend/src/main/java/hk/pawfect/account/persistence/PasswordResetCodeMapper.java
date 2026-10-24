package hk.pawfect.account.persistence;

import hk.pawfect.account.PasswordResetCode;
import org.springframework.stereotype.Component;

@Component
public class PasswordResetCodeMapper {

    public PasswordResetCodeEntity toEntity(PasswordResetCode code) {
        PasswordResetCodeEntity entity = new PasswordResetCodeEntity();
        entity.setId(code.id());
        entity.setAccountId(code.accountId());
        entity.setCodeHash(code.codeHash());
        entity.setSentAt(code.sentAt());
        entity.setExpiresAt(code.expiresAt());
        entity.setTries(code.tries());
        entity.setConsumed(code.consumed());
        return entity;
    }

    public PasswordResetCode toDomain(PasswordResetCodeEntity entity) {
        return PasswordResetCode.reconstitute(entity.getId(), entity.getAccountId(), entity.getCodeHash(),
                entity.getSentAt(), entity.getExpiresAt(), entity.getTries(), entity.isConsumed());
    }
}
