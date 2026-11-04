package hk.pawfect.review.notification;
import hk.pawfect.review.persistence.EmailJobEntity;
import hk.pawfect.review.persistence.EmailJobRepository;
import hk.pawfect.review.persistence.MessageEntity;
import hk.pawfect.review.persistence.MessageRepository;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.persistence.ReportEntity;
import hk.pawfect.review.persistence.ReviewEntity;

import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;import java.time.Clock;
@Service("reviewNotificationService")
public class NotificationService {
 private final MessageRepository messages;private final EmailJobRepository jobs;private final AccountDirectory directory;private final Clock clock;
 public NotificationService(MessageRepository messages,EmailJobRepository jobs,AccountDirectory directory,Clock clock){this.messages=messages;this.jobs=jobs;this.directory=directory;this.clock=clock;}
 @Transactional public void review(ReviewEntity review){
  var m=new MessageEntity();m.id="v2:review:"+review.id+":"+review.sitterId;m.userId=review.sitterId;m.senderUserId=review.ownerId;m.reviewId=review.id;m.createdAt=review.createdAt;
  m.text=NotificationText.review(directory.find(review.sitterId).name(),directory.find(review.ownerId).name(),review);
  save(m,"Pawfect - you received a new review");
 }
 @Transactional public void report(ReportEntity report,String user,String event){
  var m=new MessageEntity();m.id="v2:"+event+":"+report.id+":"+user;m.reportId=report.id;m.userId=user;m.createdAt=clock.instant();
  m.text=event.equals("submitted")?NotificationText.submitted(report,user,directory.find(user).name()):NotificationText.format(report,user,directory.find(user).name());
  save(m,event.equals("submitted")?"Pawfect report received - investigation pending":"Pawfect report investigation outcome");
 }
 private void save(MessageEntity m,String subject){messages.saveAndFlush(m);var j=new EmailJobEntity();j.id=m.id;j.messageId=m.id;j.userId=m.userId;j.subject=subject;j.status="PENDING";j.nextAttemptAt=m.createdAt;jobs.saveAndFlush(j);}
}
