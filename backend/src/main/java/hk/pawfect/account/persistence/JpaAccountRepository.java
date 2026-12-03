package hk.pawfect.account.persistence;

import hk.pawfect.account.Account;
import hk.pawfect.account.AccountRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JpaAccountRepository implements AccountRepository {

    private final AccountJpaRepository jpa;
    private final AccountMapper mapper;

    public JpaAccountRepository(AccountJpaRepository jpa, AccountMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Account save(Account account) {
        jpa.save(mapper.toEntity(account));
        return account;
    }

    @Override
    public Optional<Account> findById(String id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<Account> findByEmail(String email) {
        return jpa.findByEmail(Account.normalizeEmail(email)).map(mapper::toDomain);
    }

    @Override
    public java.util.List<Account> findAll() {
        return jpa.findAll().stream().map(mapper::toDomain).toList();
    }
}
