package hk.pawfect.account;

import java.util.Optional;

public interface AccountRepository {

    Account save(Account account);

    Optional<Account> findById(String id);

    Optional<Account> findByEmail(String email);
}
