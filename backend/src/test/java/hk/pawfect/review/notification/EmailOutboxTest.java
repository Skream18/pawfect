package hk.pawfect.review.notification;
import hk.pawfect.review.persistence.EmailJobEntity;
import hk.pawfect.review.persistence.EmailJobRepository;
import hk.pawfect.review.persistence.MessageEntity;
import hk.pawfect.review.persistence.MessageRepository;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.api.ReviewProblem;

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

 @org.junit.jupiter.params.ParameterizedTest
 @org.junit.jupiter.params.provider.ValueSource(strings={"WAITING_CONFIGURATION","WAITING_RECIPIENT","RETRY"})
 void deliveryRecoversWhenTheBlockingConditionClears(String expectedState) {
  if(expectedState.equals("WAITING_CONFIGURATION")) when(gateway.configured()).thenReturn(false);
  else if(expectedState.equals("WAITING_RECIPIENT")) when(directory.find("mei")).thenReturn(new AccountDirectory.Entry("mei","Mei","OWNER",""));
  else when(gateway.send(anyString(),anyString(),anyString())).thenThrow(new IllegalStateException("temporary")).thenReturn(new EmailGateway.Receipt("<recovered@example.test>","250 accepted"));
  worker.deliver(job.id);assertThat(job.status).isEqualTo(expectedState);
  Instant due=job.nextAttemptAt;
  when(gateway.configured()).thenReturn(true);
  when(directory.find("mei")).thenReturn(new AccountDirectory.Entry("mei","Mei","OWNER","mei@example.test"));
  var resumed=new EmailOutbox(jobs,messages,directory,gateway,Clock.fixed(due,ZoneOffset.UTC));
  resumed.deliver(job.id);resumed.deliver(job.id);
  assertThat(job.status).isEqualTo("SENT");assertThat(job.lastError).isNull();assertThat(job.nextAttemptAt).isNull();
  assertThat(job.attempts).isEqualTo(expectedState.equals("RETRY")?2:1);
  verify(gateway,times(expectedState.equals("RETRY")?2:1)).send(anyString(),anyString(),anyString());
 }
 @Test void missingSourceMessageNeverConsumesAnAttemptOrCallsSmtp() {
  when(messages.findById("m")).thenReturn(Optional.empty());
  assertThatThrownBy(() -> worker.deliver(job.id)).isInstanceOf(ReviewProblem.class).hasMessageContaining("source message missing");
  assertThat(job.attempts).isZero();verify(gateway,never()).send(anyString(),anyString(),anyString());
 }
}
