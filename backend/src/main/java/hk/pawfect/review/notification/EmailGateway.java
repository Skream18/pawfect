package hk.pawfect.review.notification;
public interface EmailGateway {
    record Receipt(String messageId, String smtpResponse) {}
    boolean configured();
    Receipt send(String recipient,String subject,String text);
}
