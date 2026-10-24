package hk.pawfect.account;

import java.util.Optional;

public interface PasswordResetCodeRepository {

    PasswordResetCode save(PasswordResetCode code);

    /** The latest code that has not been used or replaced. */
    Optional<PasswordResetCode> findActive(String accountId);

    /** A new code replaces any code still outstanding for this account. */
    void invalidateActive(String accountId);
}
