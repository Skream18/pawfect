package hk.pawfect.review.notification;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.review.ReviewProblem;

import org.junit.jupiter.api.*;import java.time.*;import java.util.*;import static org.assertj.core.api.Assertions.*;import static org.mockito.Mockito.*;
class EmailOutboxTest {
 EmailJobRepository jobs=mock(EmailJobRepository.class);MessageRepository messages=mock(MessageRepository.class);AccountDirectory directory=mock(AccountDirectory.class);EmailGateway gateway=mock(EmailGateway.class);
 Instant now=Instant.parse("2026-10-25T12:00:00Z");Clock clock=Clock.fixed(now,ZoneOffset.UTC);EmailOutbox worker=new EmailOutbox(jobs,messages,directory,gateway,clock);EmailJobEntity job;MessageEntity message;
 @BeforeEach void setup(){job=new EmailJobEntity();job.id="v2:review:n:mei";job.messageId="m";job.userId="mei";job.subject="Pawfect - you received a new review";job.status="PENDING";message=new MessageEntity();message.id="m";message.text="Outcome";when(jobs.lockById(job.id)).thenReturn(Optional.of(job));when(messages.findById("m")).thenReturn(Optional.of(message));when(gateway.configured()).thenReturn(true);when(directory.find("mei")).thenReturn(new AccountDirectory.Entry("mei","Mei","OWNER","mei@example.test"));}
 @Test void successfulDeliveryIsNotRepeated(){worker.deliver(job.id);worker.deliver(job.id);assertThat(job.status).isEqualTo("SENT");assertThat(job.attempts).isEqualTo(1);assertThat(message.text).isEqualTo("Outcome");verify(gateway,times(1)).send(eq("mei@example.test"),eq(job.subject),eq("Outcome"));}
 @Test void retriesAreBoundedAndDelayed(){doThrow(new IllegalStateException("secret")).when(gateway).send(anyString(),anyString(),anyString());worker.deliver(job.id);assertThat(job.status).isEqualTo("RETRY");assertThat(job.lastError).doesNotContain("secret");worker.deliver(job.id);verify(gateway,times(1)).send(anyString(),anyString(),anyString());job.attempts=4;job.nextAttemptAt=now;worker.deliver(job.id);assertThat(job.status).isEqualTo("FAILED");worker.deliver(job.id);verify(gateway,times(2)).send(anyString(),anyString(),anyString());}
 @Test void missingConfigurationDoesNotConsumeAttempts(){when(gateway.configured()).thenReturn(false);worker.deliver(job.id);assertThat(job.status).isEqualTo("WAITING_CONFIGURATION");assertThat(job.attempts).isZero();}
 @Test void missingRecipientsAndUnknownAccountsAreNotSent(){for(String address:Arrays.asList(null,"","mei@demo.pawfect.hk")){job.nextAttemptAt=null;when(directory.find("mei")).thenReturn(new AccountDirectory.Entry("mei","Mei","OWNER",address));worker.deliver(job.id);assertThat(job.status).isEqualTo("WAITING_RECIPIENT");}job.nextAttemptAt=null;when(directory.find("mei")).thenThrow(ReviewProblem.missing("Missing"));worker.deliver(job.id);assertThat(job.status).isEqualTo("WAITING_RECIPIENT");verify(gateway,never()).send(anyString(),anyString(),anyString());}
 @Test void unknownNotDueAndNonDeliveryJobsAreIgnored(){when(jobs.lockById("unknown")).thenReturn(Optional.empty());worker.deliver("unknown");job.nextAttemptAt=now.plusSeconds(60);worker.deliver(job.id);job.nextAttemptAt=null;job.status="NOT_REQUESTED";worker.deliver(job.id);verify(gateway,never()).send(anyString(),anyString(),anyString());}
 @Test void schedulerQueriesOnlyOneBoundedBatchAndContinuesAfterAJobFailure(){var outbox=mock(EmailOutbox.class);when(jobs.findDueIds(eq(now),any())).thenReturn(List.of("v2:first","v2:second"));doThrow(new IllegalStateException()).when(outbox).deliver("v2:first");new EmailOutboxJob(jobs,outbox,clock).run();verify(outbox).deliver("v2:first");verify(outbox).deliver("v2:second");var request=org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);verify(jobs).findDueIds(eq(now),request.capture());assertThat(request.getValue().getPageSize()).isEqualTo(25);verify(jobs,never()).findAll();}

 @org.junit.jupiter.params.ParameterizedTest(name="scheduler processes {0} due jobs")
 @org.junit.jupiter.params.provider.ValueSource(ints={0,1,2})
 void schedulerLoopCoversZeroOneAndMultipleIterations(int count) {
  var dispatcher=mock(EmailOutbox.class);
  var ids=java.util.stream.IntStream.range(0,count).mapToObj(i -> "v2:job:"+i).toList();
  when(jobs.findDueIds(eq(now),any())).thenReturn(ids);
  new EmailOutboxJob(jobs,dispatcher,clock).run();
  var order=inOrder(dispatcher);
  for(String id:ids) order.verify(dispatcher).deliver(id);
  verifyNoMoreInteractions(dispatcher);
 }
}
