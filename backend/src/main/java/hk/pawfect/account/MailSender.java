package hk.pawfect.account;

/** Where a one-time code is delivered. The demo logs it; a real mailbox can replace this later. */
public interface MailSender {

    void send(String to, String subject, String body);
}
