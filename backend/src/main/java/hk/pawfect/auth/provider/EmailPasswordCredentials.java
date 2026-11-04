package hk.pawfect.auth.provider;

/** An email address and password, checked by {@link EmailAuth}. */
public record EmailPasswordCredentials(String email, String password) implements Credentials {

    @Override
    public String provider() {
        return EmailAuth.PROVIDER_NAME;
    }

    /** Never prints the password, e.g. in logs. */
    @Override
    public String toString() {
        return "EmailPasswordCredentials[email=" + email + ", password=****]";
    }
}
