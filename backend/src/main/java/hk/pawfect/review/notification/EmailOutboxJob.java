package hk.pawfect.review.notification;
import hk.pawfect.review.persistence.EmailJobRepository;
import org.springframework.stereotype.Component;import org.springframework.scheduling.annotation.Scheduled;import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;import java.time.Clock;
@Component @ConditionalOnProperty(name="pawfect.mail.worker-enabled",havingValue="true",matchIfMissing=true)
public class EmailOutboxJob {
 private final EmailJobRepository jobs;private final EmailOutbox outbox;private final Clock clock;
 public EmailOutboxJob(EmailJobRepository jobs,EmailOutbox outbox,Clock clock){this.jobs=jobs;this.outbox=outbox;this.clock=clock;}
 @Scheduled(fixedDelayString="${pawfect.mail.poll-ms:60000}") public void run(){
  for(String id:jobs.findDueIds(clock.instant(),org.springframework.data.domain.PageRequest.of(0,25)))try{outbox.deliver(id);}catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Email job deferred: {}",id);}
 }
}
