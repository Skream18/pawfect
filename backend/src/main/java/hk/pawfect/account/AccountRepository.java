package hk.pawfect.account;

import java.util.Optional;

public interface AccountRepository {

    Account save(Account account);

    Optional<Account> findById(String id);

    Optional<Account> findByEmail(String email);

    /** Every seeded or created account, for the admin's list. */
    default java.util.List<Account> findAll() {
        return java.util.List.of();
    }
}
