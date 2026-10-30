package hk.pawfect.auth.mail;

import com.sendgrid.Method;
import com.sendgrid.Request;
import com.sendgrid.Response;
import com.sendgrid.SendGrid;
import hk.pawfect.auth.AuthTestProperties;
import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.auth.otp.OtpPurpose;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The SendGrid sender, without the network: the real SendGrid client is swapped for {@link FakeSendGrid}, which
 * records the request and answers with a chosen HTTP status (or fails like an unreachable server would).
 */
class SendGridEmailSenderTest {

    private static final OtpEmail SIGN_UP = new OtpEmail("mei@example.com", "123456", OtpPurpose.REGISTER, Duration.ofMinutes(10));
    private static final OtpEmail RESET = new OtpEmail("mei@example.com", "654321", OtpPurpose.RESET_PASSWORD, Duration.ofMinutes(10));

    @Test
    void refusesToStartWithoutAnApiKey() {
        assertThatThrownBy(() -> new SendGridEmailSender(properties("  ", "no-reply@pawfect.hk", "", false)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SENDGRID_API_KEY");
    }

    @Test
    void refusesToStartWithoutASender() {
        assertThatThrownBy(() -> new SendGridEmailSender(properties("SG.test-key", " ", "", false)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MAIL_FROM_ADDRESS");
    }

    @Test
    void sendsAPlainEmailWithTextAndHtml() {
        FakeSendGrid sendGrid = new FakeSendGrid(202, Map.of("X-Message-Id", "msg-1"), null);

        sender(properties("SG.test-key", "no-reply@pawfect.hk", "", false), sendGrid).sendOtp(SIGN_UP);

        Request request = sendGrid.lastRequest;
        assertThat(request.getMethod()).isEqualTo(Method.POST);
        assertThat(request.getEndpoint()).isEqualTo("mail/send");
        assertThat(request.getBody())
                .contains("mei@example.com")
                .contains("no-reply@pawfect.hk")
                .contains("123456 is your Pawfect sign-up code")
                .contains("text/plain")
                .contains("text/html")
                .doesNotContain("template_id")
                .doesNotContain("sandbox_mode");
    }

    @Test
    void usesTheDynamicTemplateAndSandboxWhenConfigured() {
        FakeSendGrid sendGrid = new FakeSendGrid(202, Map.of(), null);

        sender(properties("SG.test-key", "no-reply@pawfect.hk", "d-template-1", true), sendGrid).sendOtp(RESET);

        assertThat(sendGrid.lastRequest.getBody())
                .contains("d-template-1")
                .contains("dynamic_template_data")
                .contains("654321")
                .contains("RESET_PASSWORD")
                .contains("sandbox_mode");
    }

    @Test
    void acceptsASuccessWithoutResponseHeaders() {
        FakeSendGrid sendGrid = new FakeSendGrid(200, null, null);

        assertThatCode(() -> sender(properties("SG.test-key", "no-reply@pawfect.hk", "", false), sendGrid).sendOtp(SIGN_UP))
                .doesNotThrowAnyException();
    }

    @Test
    void aRefusalBecomesADeliveryError() {
        FakeSendGrid sendGrid = new FakeSendGrid(401, Map.of(), null);
        SendGridEmailSender sender = sender(properties("SG.test-key", "no-reply@pawfect.hk", "", false), sendGrid);

        assertThatThrownBy(() -> sender.sendOtp(SIGN_UP))
                .isInstanceOfSatisfying(EmailDeliveryException.class, e -> {
                    assertThat(e.code()).isEqualTo("EMAIL_DELIVERY_FAILED");
                    assertThat(e.status()).isEqualTo(HttpStatus.BAD_GATEWAY);
                    assertThat(e.providerDetail()).isEqualTo("SendGrid HTTP 401");
                    assertThat(e.getMessage()).doesNotContain("SendGrid");
                });
    }

    @Test
    void anUnexpectedStatusBelow200IsAlsoADeliveryError() {
        FakeSendGrid sendGrid = new FakeSendGrid(100, Map.of(), null);
        SendGridEmailSender sender = sender(properties("SG.test-key", "no-reply@pawfect.hk", "", false), sendGrid);

        assertThatThrownBy(() -> sender.sendOtp(SIGN_UP))
                .isInstanceOfSatisfying(EmailDeliveryException.class,
                        e -> assertThat(e.providerDetail()).isEqualTo("SendGrid HTTP 100"));
    }

    @Test
    void anUnreachableProviderBecomesADeliveryError() {
        IOException down = new IOException("connection refused");
        FakeSendGrid sendGrid = new FakeSendGrid(0, null, down);
        SendGridEmailSender sender = sender(properties("SG.test-key", "no-reply@pawfect.hk", "", false), sendGrid);

        assertThatThrownBy(() -> sender.sendOtp(SIGN_UP))
                .isInstanceOfSatisfying(EmailDeliveryException.class, e -> {
                    assertThat(e.providerDetail()).isEqualTo("SendGrid unreachable: connection refused");
                    assertThat(e.getCause()).isSameAs(down);
                });
    }

    private static AuthProperties properties(String apiKey, String fromAddress, String templateId, boolean sandbox) {
        return AuthTestProperties.builder()
                .mail(new AuthProperties.Mail("sendgrid", apiKey, fromAddress, "Pawfect", templateId, sandbox))
                .build();
    }

    private static SendGridEmailSender sender(AuthProperties properties, FakeSendGrid sendGrid) {
        SendGridEmailSender sender = new SendGridEmailSender(properties);
        ReflectionTestUtils.setField(sender, "client", sendGrid);
        return sender;
    }

    /** Stands in for SendGrid's servers: records the request instead of sending it. */
    static final class FakeSendGrid extends SendGrid {

        private final int status;
        private final Map<String, String> headers;
        private final IOException failure;
        Request lastRequest;

        FakeSendGrid(int status, Map<String, String> headers, IOException failure) {
            super("SG.fake-key-for-tests");
            this.status = status;
            this.headers = headers;
            this.failure = failure;
        }

        @Override
        public Response api(Request request) throws IOException {
            lastRequest = request;
            if (failure != null) throw failure;
            return new Response(status, "{}", headers);
        }
    }
}
