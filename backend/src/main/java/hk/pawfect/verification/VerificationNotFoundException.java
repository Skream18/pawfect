package hk.pawfect.verification;

/** No verification application with this id. */
public class VerificationNotFoundException extends RuntimeException {

    public VerificationNotFoundException(String id) {
        super("No verification application " + id);
    }
}
