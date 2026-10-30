package hk.pawfect.auth.mail;

import hk.pawfect.auth.otp.OtpPurpose;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** The wording of the code email: one version for sign-up and one for "Forgot password?". */
class OtpEmailContentTest {

    private static final OtpEmail SIGN_UP = new OtpEmail("mei@example.com", "123456", OtpPurpose.REGISTER, Duration.ofMinutes(10));
    private static final OtpEmail RESET = new OtpEmail("mei@example.com", "654321", OtpPurpose.RESET_PASSWORD, Duration.ofMinutes(10));

    @Test
    void signUpEmailNamesTheCodeAndItsLifetime() {
        assertThat(OtpEmailContent.subject(SIGN_UP)).isEqualTo("123456 is your Pawfect sign-up code");
        assertThat(OtpEmailContent.text(SIGN_UP))
                .startsWith("Welcome to Pawfect.")
                .contains("    123456")
                .contains("expires in 10 minutes");
        assertThat(OtpEmailContent.html(SIGN_UP))
                .startsWith("<!doctype html>")
                .contains("Welcome to Pawfect.")
                .contains(">123456<")
                .contains("expires in 10 minutes")
                .contains("width=\"100%\"");
    }

    @Test
    void resetEmailUsesTheResetWording() {
        assertThat(OtpEmailContent.subject(RESET)).isEqualTo("654321 is your Pawfect password reset code");
        assertThat(OtpEmailContent.text(RESET)).startsWith("Someone asked to reset the password").contains("    654321");
        assertThat(OtpEmailContent.html(RESET)).contains("Someone asked to reset the password").contains(">654321<");
    }

    @Test
    void aLifetimeUnderAMinuteIsShownAsOneMinute() {
        OtpEmail shortLived = new OtpEmail("mei@example.com", "123456", OtpPurpose.REGISTER, Duration.ofSeconds(20));

        assertThat(shortLived.validForMinutes()).isEqualTo(1);
        assertThat(OtpEmailContent.text(shortLived)).contains("expires in 1 minutes");
    }
}
