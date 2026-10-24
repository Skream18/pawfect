package hk.pawfect.auth.mail;

import hk.pawfect.auth.AuthException;
import org.springframework.http.HttpStatus;

/**
 * The email provider didn't accept the message. Answered as 502 so the person can simply try again; the
 * provider's own explanation stays in {@link #providerDetail()} for the logs and is never sent to the client.
 */
public class EmailDeliveryException extends AuthException {

    private final String providerDetail;

    public EmailDeliveryException(String providerDetail, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, "EMAIL_DELIVERY_FAILED", "We couldn't send the email just now. Try again in a minute.");
        this.providerDetail = providerDetail;
        if (cause != null) initCause(cause);
    }

    public String providerDetail() {
        return providerDetail;
    }
}
