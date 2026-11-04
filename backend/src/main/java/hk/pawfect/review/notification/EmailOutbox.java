package hk.pawfect.review.notification;
import hk.pawfect.review.persistence.EmailJobRepository;
import hk.pawfect.review.persistence.MessageRepository;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.api.ReviewProblem;

import java.time.Clock;import java.time.temporal.ChronoUnit;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
@Service public class EmailOutbox {
 private final EmailJobRepository jobs;private final MessageRepository messages;private final AccountDirectory directory;private final EmailGateway gateway;private final Clock clock;
 public EmailOutbox(EmailJobRepository jobs,MessageRepository messages,AccountDirectory directory,EmailGateway gateway,Clock clock){this.jobs=jobs;this.messages=messages;this.directory=directory;this.gateway=gateway;this.clock=clock;}
 /** Row locking prevents concurrent dispatch; SMTP remains at-least-once across a process crash. */
 @Transactional public void deliver(String id){
  var j=jobs.lockById(id).orElse(null);if(j==null||!java.util.Set.of("PENDING","RETRY","WAITING_CONFIGURATION","WAITING_RECIPIENT").contains(j.status)||j.attempts>=5||(j.nextAttemptAt!=null&&j.nextAttemptAt.isAfter(clock.instant())))return;
  if(!gateway.configured()){j.status="WAITING_CONFIGURATION";j.nextAttemptAt=clock.instant().plus(1,ChronoUnit.MINUTES);return;}
  String email;try{email=directory.find(j.userId).email();}catch(ReviewProblem missing){email=null;}
  if(email==null||email.isBlank()||email.endsWith("@demo.pawfect.hk")){j.status="WAITING_RECIPIENT";j.nextAttemptAt=clock.instant().plus(1,ChronoUnit.MINUTES);return;}
  var m=messages.findById(j.messageId).orElseThrow(()->ReviewProblem.missing("Email source message missing."));j.attempts++;
  try{gateway.send(email,j.subject,m.text);j.status="SENT";j.lastError=null;j.nextAttemptAt=null;}
  catch(RuntimeException e){j.status=j.attempts>=5?"FAILED":"RETRY";j.lastError="SMTP delivery failed; verify the server configuration.";j.nextAttemptAt=clock.instant().plus(1L<<j.attempts,ChronoUnit.MINUTES);}
 }
}
