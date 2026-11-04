package hk.pawfect.auth.jwt;

/** Custom claim names in Pawfect access tokens. The user id is the standard {@code sub} claim. */
public final class JwtClaims {

    public static final String ROLE = "role";
    public static final String EMAIL = "email";
    public static final String NAME = "name";

    private JwtClaims() {
    }
}
