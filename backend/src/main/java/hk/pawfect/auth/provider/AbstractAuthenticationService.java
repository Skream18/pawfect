package hk.pawfect.auth.provider;

import hk.pawfect.auth.AuthException;
import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountService;
import org.springframework.http.HttpStatus;

/**
 * Behaviour shared by every provider: issuing tokens. Subclasses only decide how credentials are checked, so any
 * provider can be used wherever an {@link AuthenticationService} is expected (Liskov Substitution Principle).
 */
public abstract class AbstractAuthenticationService implements AuthenticationService {

    protected final UserAccountService users;
    private final JwtTokenService tokens;

    protected AbstractAuthenticationService(UserAccountService users, JwtTokenService tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    @Override
    public AuthResult refreshToken(String userId) {
        UserAccount account = users.findById(userId)
                .orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "This account no longer exists. Sign in again."));
        users.requireEnabled(account);
        return signedIn(account);
    }

    /** The account plus a new access token from this provider. */
    protected AuthResult signedIn(UserAccount account) {
        return new AuthResult(account, tokens.issue(account), getProviderName());
    }
}
