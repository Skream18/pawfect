package hk.pawfect.review.notification;
import org.springframework.core.env.Environment;
import jakarta.mail.*;
import jakarta.mail.internet.*;
import org.eclipse.angus.mail.smtp.SMTPTransport;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;
@Component
public class SmtpEmailGateway implements EmailGateway {
    private final Environment env;
    public SmtpEmailGateway(Environment env) {this.env=env;}
    public boolean configured() {return !env.getProperty("pawfect.mail.host", "").isBlank() && !env.getProperty("pawfect.mail.from", "").isBlank();}
    public Receipt send(String recipient,String subject,String text) {
        var sender=new JavaMailSenderImpl();sender.setHost(env.getRequiredProperty("pawfect.mail.host"));sender.setPort(env.getProperty("pawfect.mail.port",Integer.class,587));
        sender.setUsername(env.getProperty("pawfect.mail.username", ""));sender.setPassword(env.getProperty("pawfect.mail.password", ""));
        var properties=sender.getJavaMailProperties();
        String from=env.getRequiredProperty("pawfect.mail.from");
        properties.setProperty("mail.host",from.substring(from.lastIndexOf('@')+1));
        properties.setProperty("mail.smtp.localhost",env.getProperty("pawfect.mail.ehlo-name", "localhost"));
        properties.setProperty("mail.smtp.auth",String.valueOf(!sender.getUsername().isBlank()));
        properties.setProperty("mail.smtp.starttls.enable",env.getProperty("pawfect.mail.starttls", "true"));
        properties.setProperty("mail.smtp.starttls.required",env.getProperty("pawfect.mail.starttls", "true"));
        properties.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        properties.setProperty("mail.smtp.connectiontimeout","5000");properties.setProperty("mail.smtp.timeout","5000");properties.setProperty("mail.smtp.writetimeout","5000");
        var message=sender.createMimeMessage();
        SMTPTransport transport=null;
        try {
            message.setFrom(new InternetAddress(from,"Pawfect",java.nio.charset.StandardCharsets.UTF_8.name()));
            message.setRecipients(Message.RecipientType.TO,InternetAddress.parse(recipient,true));
            message.setSubject(subject,java.nio.charset.StandardCharsets.UTF_8.name());
            message.setSentDate(new java.util.Date());
            var plain=new MimeBodyPart();plain.setText(PawfectEmailTemplate.plainText(text),java.nio.charset.StandardCharsets.UTF_8.name());
            var html=new MimeBodyPart();html.setContent(PawfectEmailTemplate.html(subject,text),"text/html; charset=UTF-8");
            var alternatives=new MimeMultipart("alternative");alternatives.addBodyPart(plain);alternatives.addBodyPart(html);
            message.setContent(alternatives);message.saveChanges();
            transport=(SMTPTransport)sender.getSession().getTransport("smtp");
            transport.connect(sender.getHost(),sender.getPort(),sender.getUsername().isBlank()?null:sender.getUsername(),sender.getPassword());
            transport.sendMessage(message,message.getAllRecipients());
            int code=transport.getLastReturnCode();
            if(code<200 || code>=300) throw new MessagingException("SMTP did not return a positive completion response.");
            var receipt=new Receipt(message.getMessageID(),transport.getLastServerResponse().strip());
            org.slf4j.LoggerFactory.getLogger(SmtpEmailGateway.class).info("SMTP acceptance: recipient={}, messageId={}, response={}",recipient,receipt.messageId(),receipt.smtpResponse());
            return receipt;
        } catch(MessagingException | java.io.UnsupportedEncodingException e) {
            throw new org.springframework.mail.MailSendException("Pawfect SMTP submission was not confirmed.",e);
        } finally {
            if(transport!=null) try {transport.close();} catch(MessagingException ignored) {
                // A QUIT/connection-close failure must not turn an accepted message into a retry.
            }
        }
    }
}
