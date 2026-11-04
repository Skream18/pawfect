package hk.pawfect.auth.provider;

/**
 * One way of signing in (report section 4.2.4, Interface Segregation Principle). The interface holds only the three
 * authentication operations, so a provider never has to implement anything unrelated such as profiles or bookings.
 *
 * <p>Implementations: {@link EmailAuth} (email and password) and {@link GoogleAuth} (a Google account). Adding a new
 * provider, for example a FacebookAuth class, means adding one new implementation; no existing class changes
 * (Open-Closed Principle). The {@code UserController} only depends on this interface (Dependency Inversion Principle).
 */
public interface AuthenticationService {

    /** Checks the credentials, finds or creates the account, and returns it with a new Pawfect access token. */
    AuthResult authenticate(Credentials credentials);

    /** Issues a fresh access token for an account that is already signed in. */
    AuthResult refreshToken(String userId);

    /** The provider's name, e.g. "email" or "google". */
    String getProviderName();
}
