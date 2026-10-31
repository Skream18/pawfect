package hk.pawfect.auth.provider;

import hk.pawfect.auth.config.GoogleOAuth2ClientConfig;
import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.user.UserAccountService;
import org.springframework.stereotype.Component;

/**
 * Signs in with a Google account (report section 4.2.4, GoogleAuth). Google has already confirmed who the person is;
 * this finds or creates the Pawfect account and issues Pawfect's own token.
 */
@Component
public class GoogleAuth extends AbstractAuthenticationService {

    public static final String PROVIDER_NAME = GoogleOAuth2ClientConfig.REGISTRATION_ID;

    public GoogleAuth(UserAccountService users, JwtTokenService tokens) {
        super(users, tokens);
    }

    /** Fails with EMAIL_NOT_VERIFIED, ROLE_REQUIRED, ROLE_NOT_ALLOWED or GOOGLE_ACCOUNT_MISMATCH when a rule is broken. */
    @Override
    public AuthResult authenticate(Credentials credentials) {
        if (!(credentials instanceof ThirdPartyCredentials google) || !PROVIDER_NAME.equals(google.provider())) {
            throw new IllegalArgumentException("GoogleAuth needs credentials confirmed by Google");
        }
        return signedIn(users.resolveGoogleUser(google.subject(), google.email(), google.emailVerified(),
                google.name(), google.requestedRole()));
    }

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }
}
