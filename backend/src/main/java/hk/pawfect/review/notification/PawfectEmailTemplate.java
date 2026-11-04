package hk.pawfect.review.notification;
import java.util.Arrays;
import java.util.stream.Collectors;
/** Email-safe app styling: inline CSS, table layout, and system font fallbacks. */
public final class PawfectEmailTemplate {
    private PawfectEmailTemplate() {}
    private static String body(String text) {
        String value=text.stripTrailing();
        String signoff="Warm regards,\nThe Pawfect Team\nPet care, with peace of mind.";
        // Strip only the generated trailing sign-off, never matching words inside a review.
        if(value.endsWith(signoff)) value=value.substring(0,value.length()-signoff.length()).stripTrailing();
        return value.replaceFirst("\\n\\nPawfect$", "");
    }
    public static String plainText(String text) {
        return body(text)+"\n\nWarm regards,\nThe Pawfect Team\nPet care, with peace of mind.\nHong Kong\n\nQuestions or need assistance? Contact us at prin.sasuke@gmail.com.";
    }
    public static String html(String subject, String text) {
        String paragraphs = Arrays.stream(body(text).replace("\r\n", "\n").split("\n\s*\n"))
            .map(paragraph -> "<p style=\"margin:0 0 20px;font-family:Arial,Helvetica,sans-serif;font-size:16px;line-height:1.7;color:#1c1a17;overflow-wrap:anywhere;\">" + escape(paragraph).replace("\n", "<br>") + "</p>")
            .collect(Collectors.joining());
        String label = subject.toLowerCase(java.util.Locale.ROOT).contains("setup test") ? "TEST EMAIL" : "PAWFECT UPDATE";
        return """
            <!doctype html>
            <html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>%s</title></head>
            <body style="margin:0;padding:0;background-color:#f7f4ef;color:#1c1a17;">
            <div style="display:none;max-height:0;overflow:hidden;opacity:0;">%s</div>
            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f7f4ef;"><tr><td align="center" style="padding:40px 16px;">
            <table role="presentation" width="600" cellpadding="0" cellspacing="0" style="width:100%%;max-width:600px;">
            <tr><td style="padding:0 0 28px;border-bottom:1px solid #e3ddd2;"><span style="font-family:Georgia,'Times New Roman',serif;font-size:38px;letter-spacing:-1px;color:#a9542f;">Pawfect</span><p style="margin:8px 0 0;font-family:Arial,Helvetica,sans-serif;font-size:13px;color:#6b645b;">Pet care, with peace of mind.</p></td></tr>
            <tr><td style="padding:28px 0;">
            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color:#fffdf9;border:1px solid #e3ddd2;border-radius:10px;"><tr><td style="padding:32px 28px;">
            <span style="display:inline-block;padding:6px 10px;border-radius:6px;background-color:#e8e3da;color:#4a453f;font-family:Arial,Helvetica,sans-serif;font-size:11px;font-weight:bold;letter-spacing:1px;">%s</span>
            <h1 style="margin:22px 0 24px;font-family:Georgia,'Times New Roman',serif;font-size:28px;font-weight:normal;line-height:1.25;color:#2e3b33;">%s</h1>
            %s
            <div style="border-top:1px solid #e3ddd2;padding-top:22px;margin-top:24px;">
            <p style="margin:0 0 8px;font-family:Arial,Helvetica,sans-serif;font-size:14px;line-height:1.7;color:#6b645b;">Warm regards,</p>
            <p style="margin:0;font-family:Georgia,'Times New Roman',serif;font-size:23px;line-height:1.4;color:#a9542f;">The Pawfect Team</p>
            <p style="margin:6px 0 0;font-family:Arial,Helvetica,sans-serif;font-size:12px;line-height:1.7;color:#6b645b;">Pet care, with peace of mind.<br>Hong Kong</p>
            <p style="margin:14px 0 0;font-family:Arial,Helvetica,sans-serif;font-size:13px;line-height:1.7;color:#6b645b;">Questions or need assistance?<br>Contact us at <a href="mailto:prin.sasuke@gmail.com" style="color:#a9542f;text-decoration:underline;">prin.sasuke@gmail.com</a>.</p>
            </div>
            </td></tr></table>
            </td></tr>
            <tr><td style="border-top:1px solid #e3ddd2;padding-top:22px;font-family:Arial,Helvetica,sans-serif;font-size:12px;line-height:1.7;color:#6b645b;">Pawfect &middot; Hong Kong<br>This message relates to your Pawfect account. Please check the app for details.</td></tr>
            </table></td></tr></table>
            </body></html>
            """.formatted(escape(subject), escape(subject), label, escape(subject), paragraphs);
    }
    static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
