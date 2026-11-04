package hk.pawfect.auth.provider;

import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.user.UserAccount;

/** The outcome of a successful sign-in (report 5.1.2, AuthResult): the account, its access token, and the provider. */
public record AuthResult(UserAccount account, JwtTokenService.IssuedToken token, String provider) {
}
