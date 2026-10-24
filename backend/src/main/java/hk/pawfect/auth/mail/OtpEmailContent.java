package hk.pawfect.auth.mail;

import hk.pawfect.auth.otp.OtpPurpose;

/** The subject and bodies of the code email, used when no SendGrid dynamic template is configured. */
public final class OtpEmailContent {

    private OtpEmailContent() {
    }

    public static String subject(OtpEmail email) {
        return email.purpose() == OtpPurpose.REGISTER
                ? email.code() + " is your Pawfect sign-up code"
                : email.code() + " is your Pawfect password reset code";
    }

    public static String text(OtpEmail email) {
        return intro(email.purpose()) + "\n\n"
                + "    " + email.code() + "\n\n"
                + "The code works once and expires in " + email.validForMinutes() + " minutes.\n"
                + "If you didn't ask for it, you can ignore this email: nothing changes without the code.\n\n"
                + "Pawfect";
    }

    public static String html(OtpEmail email) {
        // Only the digits and fixed wording go into the markup, so nothing needs escaping.
        return """
                <!doctype html>
                <html lang="en">
                <body style="margin:0;padding:24px;background:#f6f1ea;font-family:Helvetica,Arial,sans-serif;color:#2b2420;">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0">
                    <tr><td align="center">
                      <table role="presentation" width="480" cellspacing="0" cellpadding="0"
                             style="max-width:480px;background:#ffffff;border-radius:12px;padding:32px;">
                        <tr><td style="font-size:22px;font-weight:bold;padding-bottom:16px;">Pawfect</td></tr>
                        <tr><td style="font-size:16px;line-height:24px;padding-bottom:24px;">%s</td></tr>
                        <tr><td style="font-size:34px;letter-spacing:8px;font-weight:bold;padding-bottom:24px;">%s</td></tr>
                        <tr><td style="font-size:14px;line-height:22px;color:#6b5f57;">
                          The code works once and expires in %d minutes.<br>
                          If you didn't ask for it, you can ignore this email: nothing changes without the code.
                        </td></tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(intro(email.purpose()), email.code(), email.validForMinutes());
    }

    private static String intro(OtpPurpose purpose) {
        return purpose == OtpPurpose.REGISTER
                ? "Welcome to Pawfect. Enter this code to confirm your email and create your account:"
                : "Someone asked to reset the password of your Pawfect account. Enter this code to choose a new one:";
    }
}
