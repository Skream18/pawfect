package hk.pawfect.auth.web;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import hk.pawfect.auth.AuthException;
import hk.pawfect.auth.mail.EmailDeliveryException;

/** The error responses that are hard to cause over HTTP: a race on one code, an email outage, sub-second waits. */
class AuthExceptionHandlerTest {

    private final AuthExceptionHandler handler = new AuthExceptionHandler();

    @Test
    void aCodeUsedTwiceAtOnceIsAConflict() {
        ResponseEntity<ProblemDetail> response = handler.raced(new OptimisticLockingFailureException("version changed"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getProperties()).containsEntry("code", "CODE_ALREADY_USED");
    }

    @Test
    void anEmailOutageIsABadGatewayWithoutProviderDetails() {
        ResponseEntity<ProblemDetail> response = handler.auth(new EmailDeliveryException("SendGrid HTTP 503", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody().getProperties()).containsEntry("code", "EMAIL_DELIVERY_FAILED");
        assertThat(response.getBody().getDetail()).doesNotContain("SendGrid");
    }

    @Test
    void aWaitUnderOneSecondIsSentAsOneSecond() {
        ResponseEntity<ProblemDetail> response = handler.auth(new AuthException(HttpStatus.TOO_MANY_REQUESTS, "RESEND_TOO_SOON",
                "Wait a moment.", Duration.ofMillis(200), Map.of("resendAt", "2026-01-01T00:00:00Z")));

        assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
        assertThat(response.getBody().getProperties())
                .containsEntry("code", "RESEND_TOO_SOON")
                .containsEntry("resendAt", "2026-01-01T00:00:00Z");
    }

    @Test
    void noWaitMeansNoRetryAfterHeader() {
        ResponseEntity<ProblemDetail> response = handler.auth(new AuthException(HttpStatus.BAD_REQUEST, "BAD_TICKET", "Start again."));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNull();
    }
}