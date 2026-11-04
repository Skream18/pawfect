package hk.pawfect.auth.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development only: writes the code to the application log instead of emailing it, so sign-in works
 * without a SendGrid key. Active when {@code pawfect.auth.mail.provider} is {@code log} or unset.
 * Never use it where real people sign in.
 */
@Component
@ConditionalOnProperty(name = "pawfect.auth.mail.provider", havingValue = "log", matchIfMissing = true)
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    public LoggingEmailSender() {
        log.warn("Sign-in codes are written to this log, not emailed (pawfect.auth.mail.provider=log). "
                + "Set PAWFECT_MAIL_PROVIDER=sendgrid and SENDGRID_API_KEY outside local development.");
    }

    @Override
    public void sendOtp(OtpEmail email) {
        log.warn("[DEV EMAIL] To: {} | {} code: {} (valid {} min)", email.to(), email.purpose(), email.code(), email.validForMinutes());
    }
}
