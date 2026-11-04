package hk.pawfect.auth.mail;

import com.sendgrid.Method;
import com.sendgrid.Request;
import com.sendgrid.Response;
import com.sendgrid.SendGrid;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.Content;
import com.sendgrid.helpers.mail.objects.Email;
import com.sendgrid.helpers.mail.objects.MailSettings;
import com.sendgrid.helpers.mail.objects.Personalization;
import com.sendgrid.helpers.mail.objects.Setting;
import hk.pawfect.auth.config.AuthProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Sends codes through the SendGrid v3 Mail Send API. Active when {@code pawfect.auth.mail.provider=sendgrid}. */
@Component
@ConditionalOnProperty(name = "pawfect.auth.mail.provider", havingValue = "sendgrid")
public class SendGridEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(SendGridEmailSender.class);

    private final SendGrid client;
    private final AuthProperties.Mail settings;

    public SendGridEmailSender(AuthProperties properties) {
        this.settings = properties.mail();
        if (settings.sendgridApiKey() == null || settings.sendgridApiKey().isBlank()) {
            throw new IllegalStateException("pawfect.auth.mail.provider is sendgrid but pawfect.auth.mail.sendgrid-api-key (SENDGRID_API_KEY) is empty");
        }
        if (settings.fromAddress() == null || settings.fromAddress().isBlank()) {
            throw new IllegalStateException("pawfect.auth.mail.from-address (MAIL_FROM_ADDRESS) must be a sender verified in SendGrid");
        }
        this.client = new SendGrid(settings.sendgridApiKey());
    }

    @Override
    public void sendOtp(OtpEmail email) {
        Mail mail = hasTemplate() ? templated(email) : plain(email);
        if (settings.sandboxMode()) {
            Setting sandbox = new Setting();
            sandbox.setEnable(true);
            MailSettings mailSettings = new MailSettings();
            mailSettings.setSandboxMode(sandbox);
            mail.setMailSettings(mailSettings);
        }

        Response response;
        try {
            Request request = new Request();
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());
            response = client.api(request);
        } catch (IOException e) {
            log.error("SendGrid request failed for a {} code: {}", email.purpose(), e.getMessage());
            throw new EmailDeliveryException("SendGrid unreachable: " + e.getMessage(), e);
        }

        int status = response.getStatusCode();
        if (status < 200 || status >= 300) {
            // The body explains the refusal (unverified sender, bad key...). It never contains the code.
            log.error("SendGrid refused a {} code with HTTP {}: {}", email.purpose(), status, response.getBody());
            throw new EmailDeliveryException("SendGrid HTTP " + status, null);
        }
        log.info("SendGrid accepted a {} code email (HTTP {}, message id {})", email.purpose(), status,
                response.getHeaders() == null ? "n/a" : response.getHeaders().getOrDefault("X-Message-Id", "n/a"));
    }

    private boolean hasTemplate() {
        return settings.sendgridTemplateId() != null && !settings.sendgridTemplateId().isBlank();
    }

    private Mail plain(OtpEmail email) {
        Mail mail = new Mail(sender(), OtpEmailContent.subject(email), new Email(email.to()),
                new Content("text/plain", OtpEmailContent.text(email)));
        mail.addContent(new Content("text/html", OtpEmailContent.html(email)));
        return mail;
    }

    private Mail templated(OtpEmail email) {
        Personalization personalization = new Personalization();
        personalization.addTo(new Email(email.to()));
        personalization.addDynamicTemplateData("code", email.code());
        personalization.addDynamicTemplateData("minutes", email.validForMinutes());
        personalization.addDynamicTemplateData("purpose", email.purpose().name());
        personalization.addDynamicTemplateData("subject", OtpEmailContent.subject(email));

        Mail mail = new Mail();
        mail.setFrom(sender());
        mail.setTemplateId(settings.sendgridTemplateId());
        mail.addPersonalization(personalization);
        return mail;
    }

    private Email sender() {
        return new Email(settings.fromAddress(), settings.fromName());
    }
}
