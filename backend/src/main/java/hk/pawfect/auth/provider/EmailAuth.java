package hk.pawfect.auth.provider;

import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.user.UserAccountService;
import org.springframework.stereotype.Component;

/** Signs in with an email address and password (report section 4.2.4, EmailAuth). */
@Component
public class EmailAuth extends AbstractAuthenticationService {

    public static final String PROVIDER_NAME = "email";

    public EmailAuth(UserAccountService users, JwtTokenService tokens) {
        super(users, tokens);
    }

    /** Fails with BAD_CREDENTIALS ("Invalid email or password") or ACCOUNT_LOCKED after too many wrong passwords. */
    @Override
    public AuthResult authenticate(Credentials credentials) {
        if (!(credentials instanceof EmailPasswordCredentials emailPassword)) {
            throw new IllegalArgumentException("EmailAuth needs an email address and a password");
        }
        return signedIn(users.authenticateWithPassword(emailPassword.email(), emailPassword.password()));
    }

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }
}
