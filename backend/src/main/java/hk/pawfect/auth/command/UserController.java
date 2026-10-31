package hk.pawfect.auth.command;

import hk.pawfect.auth.AuthException;
import hk.pawfect.auth.otp.OtpPurpose;
import hk.pawfect.auth.otp.OtpService;
import hk.pawfect.auth.provider.AuthResult;
import hk.pawfect.auth.provider.AuthenticationProviders;
import hk.pawfect.auth.provider.Credentials;
import hk.pawfect.auth.provider.EmailAuth;
import hk.pawfect.auth.provider.EmailPasswordCredentials;
import hk.pawfect.auth.provider.ThirdPartyCredentials;
import hk.pawfect.auth.user.EmailAddresses;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * The UserController of report sections 4.3.2 and 5.1: the one object that carries out user operations for the
 * commands (the Receiver of the Command pattern) and the central access point to user accounts for other modules.
 *
 * <p>Singleton: Spring creates exactly one instance, and {@link #getInstance()} gives code outside Spring the same
 * instance, so there is a single source of truth for users. The report's user list is kept in the database through
 * {@link UserAccountService}; sign-in methods are reached only through the {@code AuthenticationService} abstraction
 * ({@link AuthenticationProviders}), so new providers need no change here.
 */
@Component
public class UserController {

    private static final Logger log = LoggerFactory.getLogger(UserController.class);
    private static volatile UserController instance;

    private final UserAccountService users;
    private final OtpService otp;
    private final AuthenticationProviders providers;

    UserController(UserAccountService users, OtpService otp, AuthenticationProviders providers) {
        this.users = users;
        this.otp = otp;
        this.providers = providers;
        instance = this;
    }

    /** The single UserController of the running application. */
    public static UserController getInstance() {
        UserController current = instance;
        if (current == null) throw new IllegalStateException("The application has not started yet");
        return current;
    }

    // ---- Used by the authentication commands (report 5.1) ----------------------------------------------------------

    /**
     * Sign-up, last step (report 5.1.1). The email was proven with a code; the ticket is used up only once the name
     * and password are acceptable. Fails with EMAIL_TAKEN ("User Already Exists") if the email has an account.
     */
    public UserAccount register(String ticket, String name, String password) {
        users.checkRegistrationDetails(name, password);
        OtpService.RedeemedTicket proof = otp.redeemTicket(ticket, OtpPurpose.REGISTER);
        return users.registerWithPassword(proof.email(), proof.requestedRole(), name, password);
    }

    /**
     * Log-in (report 5.1.2). Email and password are checked by EmailAuth; credentials from Google or another
     * provider go through {@link #authenticateViaThirdParty}. Fails with BAD_CREDENTIALS ("Invalid email or password").
     */
    public AuthResult login(Credentials credentials) {
        return switch (credentials) {
            case EmailPasswordCredentials emailPassword -> providers.get(emailPassword.provider()).authenticate(emailPassword);
            case ThirdPartyCredentials thirdParty -> authenticateViaThirdParty(thirdParty);
        };
    }

    /** Log-in through a third-party provider such as Google (report 5.1.2, authenticateViaThirdParty). */
    public AuthResult authenticateViaThirdParty(ThirdPartyCredentials credentials) {
        return providers.get(credentials.provider()).authenticate(credentials);
    }

    /**
     * Password update, last step (report 5.1.3, SetPassword). The email was proven with a verification code; the
     * ticket is used up only once the new password is acceptable.
     */
    public UserAccount setPassword(String ticket, String newPassword) {
        users.checkNewPassword(newPassword);
        OtpService.RedeemedTicket proof = otp.redeemTicket(ticket, OtpPurpose.RESET_PASSWORD);
        return users.resetPassword(proof.email(), newPassword);
    }

    /** A new access token for a signed-in user. Tokens are the same whichever way the user signed in. */
    public AuthResult refreshToken(String userId) {
        return providers.get(EmailAuth.PROVIDER_NAME).refreshToken(userId);
    }

    // ---- Access to users for other modules (report 4.3.2) ----------------------------------------------------------

    /** The account with this id, if any (report 4.3.2, getUserById). */
    public Optional<UserAccount> getUserById(String userId) {
        return users.findById(userId);
    }

    /** The account with this email, if any (report 5.1.2, getUser). Fails with INVALID_EMAIL for a malformed address. */
    public Optional<UserAccount> getUser(String email) {
        return users.findByEmail(EmailAddresses.normalize(email));
    }

    /** The account with this id; fails with USER_NOT_FOUND (report 5.1.2 and 5.1.3, getProfile). */
    public UserAccount getProfile(String userId) {
        return getUserById(userId)
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "There's no account with this id."));
    }

    /** Every account (report 4.3.2, userList), for administration. */
    public List<UserAccount> getUserList() {
        return users.findAll();
    }

    /**
     * Starts "Forgot password?" (report 4.3.2, retrievePassword): emails a verification code if the address has an
     * active account; otherwise gives the same answer without an email.
     */
    public OtpService.CodeSent retrievePassword(String email) {
        return otp.requestCode(email, OtpPurpose.RESET_PASSWORD, null);
    }

    /**
     * Sanctions a user by disabling the account (report 4.3.2, issueSanction), e.g. after an administrator upholds a
     * user report. The account can no longer sign in or use its token.
     */
    public UserAccount issueSanction(String userId, String reason) {
        UserAccount account = users.disable(userId);
        log.info("Account {} disabled: {}", userId, reason);
        return account;
    }
}
