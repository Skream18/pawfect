package hk.pawfect.auth.mail;

import hk.pawfect.auth.otp.OtpPurpose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** Local development: the code goes to the application log instead of an inbox. */
@ExtendWith(OutputCaptureExtension.class)
class LoggingEmailSenderTest {

    @Test
    void writesTheCodeToTheLog(CapturedOutput output) {
        LoggingEmailSender sender = new LoggingEmailSender();

        sender.sendOtp(new OtpEmail("mei@example.com", "123456", OtpPurpose.REGISTER, Duration.ofMinutes(10)));

        assertThat(output.getAll())
                .contains("not emailed")
                .contains("[DEV EMAIL] To: mei@example.com | REGISTER code: 123456 (valid 10 min)");
    }
}
