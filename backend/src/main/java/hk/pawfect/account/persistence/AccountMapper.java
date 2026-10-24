package hk.pawfect.account.persistence;

import hk.pawfect.account.Account;
import org.springframework.stereotype.Component;

@Component
public class AccountMapper {

    public AccountEntity toEntity(Account account) {
        AccountEntity entity = new AccountEntity();
        entity.setId(account.id());
        entity.setEmail(account.email());
        entity.setName(account.name());
        entity.setRole(account.role());
        entity.setPasswordHash(account.passwordHash());
        entity.setActivated(account.activated());
        return entity;
    }

    public Account toDomain(AccountEntity entity) {
        return Account.reconstitute(entity.getId(), entity.getEmail(), entity.getName(), entity.getRole(),
                entity.getPasswordHash(), entity.isActivated());
    }
}
