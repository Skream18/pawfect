package hk.pawfect.auth.provider;

import hk.pawfect.shared.Role;

/**
 * What a third-party provider such as Google confirmed about the person (report 5.1.2, Authenticate via Third-Party),
 * plus the role chosen on the sign-up screen for a new account.
 */
public record ThirdPartyCredentials(String provider, String subject, String email, boolean emailVerified,
                                    String name, Role requestedRole) implements Credentials {
}
