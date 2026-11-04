package hk.pawfect.account;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** Keeps every message in memory and writes it to the log, which is the demo inbox. */
@Component
public class LoggingMailSender implements MailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingMailSender.class);

    private final List<SentMail> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(String to, String subject, String body) {
        sent.add(new SentMail(to, subject, body));
        log.info("Demo mail to {} — {}: {}", to, subject, body);
    }

    public List<SentMail> sentTo(String email) {
        return sent.stream().filter(mail -> mail.to().equals(email)).toList();
    }

    public Optional<SentMail> latestTo(String email) {
        List<SentMail> matches = sentTo(email);
        return matches.isEmpty() ? Optional.empty() : Optional.of(matches.getLast());
    }

    public void clear() {
        sent.clear();
    }

    public record SentMail(String to, String subject, String body) {
    }

    /** Exposed so tests can assert that nothing was retained. */
    public List<SentMail> all() {
        return new ArrayList<>(sent);
    }
}
