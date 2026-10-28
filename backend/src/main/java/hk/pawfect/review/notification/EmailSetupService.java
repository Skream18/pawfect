package hk.pawfect.review.notification;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.review.ReviewProblem;

import hk.pawfect.shared.Actor;
import org.springframework.stereotype.Service;
@Service
public class EmailSetupService {
    private final AccountStatus access;
    private final AccountDirectory directory;
    private final EmailGateway gateway;
    public EmailSetupService(AccountStatus access, AccountDirectory directory, EmailGateway gateway) {
        this.access=access; this.directory=directory; this.gateway=gateway;
    }
    public record EmailSetup(boolean configured, String guidance) {}
    public record TestEmailResult(String status, String message, String messageId, String smtpResponse) {}
    public EmailSetup setup(Actor actor) {
        access.requireAdmin(actor);
        return new EmailSetup(gateway.configured(), gateway.configured() ? "Sender configured. Use a test email to check authentication and delivery." : "Add your sender account SMTP settings to backend/.env, then restart the live app.");
    }
    public TestEmailResult test(Actor actor, String id) { return test(actor,id,""); }
    public TestEmailResult test(Actor actor, String id, String note) {
        access.requireAdmin(actor);
        var recipient=directory.find(id);
        if (!gateway.configured()) throw ReviewProblem.bad("Email sender is not configured. Add SMTP settings to backend/.env and restart the live app.");
        if (recipient.email()==null || recipient.email().isBlank() || recipient.email().endsWith("@demo.pawfect.hk")) throw ReviewProblem.bad("This account has no real recipient email configured on the server.");
        EmailGateway.Receipt receipt;
        if(note==null || note.length()>200) throw ReviewProblem.bad("Keep the optional test note within 200 characters.");
        String messageText="Hello "+recipient.name()+",\n\nThis is a test of Pawfect review and report notification emails. No report or account action was taken."+(note.isBlank()?"":"\n\n"+note.trim());
        String reference="PF-"+java.util.UUID.randomUUID().toString().substring(0,8);
        try {
            receipt=gateway.send(recipient.email(), "Pawfect email setup test ["+reference+"]", messageText);
        } catch (RuntimeException e) {
            throw new ReviewProblem(org.springframework.http.HttpStatus.BAD_GATEWAY, "The mail provider rejected the test or could not be reached. Check the SMTP host, port, sender, and app password. No email was confirmed as accepted.");
        }
        if(receipt==null || receipt.messageId()==null || receipt.smtpResponse()==null) throw new ReviewProblem(org.springframework.http.HttpStatus.BAD_GATEWAY,"The provider supplied no traceable acceptance receipt.");
        return new TestEmailResult("ACCEPTED", "Test "+reference+" accepted by SMTP. Message-ID: "+receipt.messageId()+". Response: "+receipt.smtpResponse()+". Inbox delivery is not yet confirmed.",receipt.messageId(),receipt.smtpResponse());
    }
}
