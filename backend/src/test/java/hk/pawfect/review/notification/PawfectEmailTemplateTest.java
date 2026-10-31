package hk.pawfect.review.notification;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class PawfectEmailTemplateTest {
    @Test void usesAppPaletteAndEmailSafeLayout() {
        String html=PawfectEmailTemplate.html("Pawfect email setup test","Hello Lin,\n\nThis is a test.");
        assertThat(html).contains("#f7f4ef","#fffdf9","#a9542f","#2e3b33","Georgia","Arial","role=\"presentation\"","max-width:600px","TEST EMAIL","Hello Lin,");
        assertThat(html).doesNotContain("<script","<link","@import");
    }
    @Test void escapesUserControlledTextAndPreservesParagraphs() {
        String html=PawfectEmailTemplate.html("Report <result>","Hello & goodbye\nsecond line\n\n<script>alert('x')</script>");
        assertThat(html).contains("Report &lt;result&gt;","Hello &amp; goodbye<br>second line","&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;","PAWFECT UPDATE");
        assertThat(html).doesNotContain("<script>alert");
    }
    @Test void signatureAppearsInHtmlAndPlainTextWithoutDuplicatingTheOldSignoff() {
        assertThat(PawfectEmailTemplate.html("Test","Hello\n\nPawfect")).contains("Warm regards,","The Pawfect Team","mailto:prin.sasuke@gmail.com","Questions or need assistance?");
        assertThat(PawfectEmailTemplate.plainText("Hello\n\nPawfect")).isEqualTo("Hello\n\nWarm regards,\nThe Pawfect Team\nPet care, with peace of mind.\nHong Kong\n\nQuestions or need assistance? Contact us at prin.sasuke@gmail.com.");
    }

}
