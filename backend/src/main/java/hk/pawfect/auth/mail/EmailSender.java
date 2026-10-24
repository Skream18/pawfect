package hk.pawfect.auth.mail;

/** Delivers transactional email for sign-in. SendGrid in real environments; the log for local development. */
public interface EmailSender {

    /** @throws EmailDeliveryException when the provider refuses or can't be reached */
    void sendOtp(OtpEmail email);
}
