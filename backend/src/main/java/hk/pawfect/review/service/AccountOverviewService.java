package hk.pawfect.review.service;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.persistence.AccountRepository;
import hk.pawfect.review.persistence.EmailJobEntity;
import hk.pawfect.review.persistence.EmailJobRepository;
import hk.pawfect.review.persistence.MessageEntity;
import hk.pawfect.review.persistence.MessageReadEntity;
import hk.pawfect.review.persistence.MessageReadRepository;
import hk.pawfect.review.persistence.MessageRepository;
import hk.pawfect.review.notification.NotificationText;
import hk.pawfect.review.persistence.ReportRepository;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.api.ReviewViews;

import hk.pawfect.shared.*;import hk.pawfect.booking.BookingRepository;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;import java.time.Clock;import java.util.*;import static hk.pawfect.review.api.ReviewViews.*;
@Service public class AccountOverviewService {
 private final MessageRepository messages;private final EmailJobRepository jobs;private final MessageReadRepository reads;private final AccountStatus status;private final AccountDirectory directory;private final AccountRepository accounts;private final ReportRepository reports;private final Clock clock;private final hk.pawfect.account.AccountRepository created;
 public AccountOverviewService(MessageRepository messages,EmailJobRepository jobs,MessageReadRepository reads,AccountStatus status,AccountDirectory directory,AccountRepository accounts,ReportRepository reports,Clock clock,hk.pawfect.account.AccountRepository created){this.messages=messages;this.jobs=jobs;this.reads=reads;this.status=status;this.directory=directory;this.accounts=accounts;this.reports=reports;this.clock=clock;this.created=created;}
 @Transactional(readOnly=true) public AccountView account(Actor actor){
  var visible=messages.findVisibleTo(actor.userId());var ids=visible.stream().map(m->m.id).toList();var deliveries=new HashMap<String,EmailJobEntity>();if(!ids.isEmpty())for(var j:jobs.findByMessageIdIn(ids))deliveries.put(j.messageId,j);
  var read=new HashMap<String,java.time.Instant>();for(var r:reads.findByUserId(actor.userId()))read.put(r.messageId,r.readAt);
  return new AccountView(status.suspended(actor.userId()),visible.stream().map(m->{var j=deliveries.get(m.id);return new NoticeView(m.id,m.userId,text(m),m.createdAt,j==null?"NOT_REQUESTED":j.status,j==null?0:j.attempts,m.reviewId,m.senderUserId,read.get(m.id));}).toList());
 }
 private String text(MessageEntity m){if(!m.text.startsWith("Report outcome: "))return m.text;return reports.findById(m.reportId).filter(r->r.resolution!=null).map(r->NotificationText.format(r,m.userId,directory.find(m.userId).name())).orElse(m.text);}
 @Transactional public void markRead(Actor actor,ReadRequest input){
  if(input==null||input.messageIds()==null||input.messageIds().size()>100)throw ReviewProblem.bad("Provide at most 100 message IDs.");
  var ids=new TreeSet<String>();for(String id:input.messageIds()){if(id==null||id.isBlank())throw ReviewProblem.bad("Invalid message ID.");ids.add(id);}
  for(String id:ids){var m=messages.lockById(id).orElseThrow(()->ReviewProblem.missing("Message not found."));if(!m.userId.equals(actor.userId())&&!actor.userId().equals(m.senderUserId))throw ReviewProblem.forbidden("This message is private.");
   if(actor.userId().equals(m.senderUserId))continue;String key=java.util.UUID.nameUUIDFromBytes((actor.userId().length()+":"+actor.userId()+m.id).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
   if(!reads.existsById(key)){var r=new MessageReadEntity();r.id=key;r.messageId=id;r.userId=actor.userId();r.readAt=clock.instant();reads.saveAndFlush(r);}
  }
 }
 @Transactional(readOnly=true) public List<Person> accounts(Actor actor){status.requireAdmin(actor);var people=new ArrayList<>(directory.all());var known=new HashSet<String>();people.forEach(e->known.add(e.id()));
  for(var a:created.findAll())if(known.add(a.id()))people.add(new AccountDirectory.Entry(a.id(),a.name(),a.role().name(),a.email()));
  people.sort(Comparator.comparing(AccountDirectory.Entry::name).thenComparing(AccountDirectory.Entry::id));
  var suspended=new HashSet<String>();for(var a:accounts.findAllById(people.stream().map(AccountDirectory.Entry::id).toList()))if(a.suspended)suspended.add(a.id);return people.stream().map(e->new Person(e.id(),e.name(),e.role(),suspended.contains(e.id()))).toList();}
}
