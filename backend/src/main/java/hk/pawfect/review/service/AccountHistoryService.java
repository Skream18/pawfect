package hk.pawfect.review.service;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.persistence.ReportFollowupRepository;
import hk.pawfect.review.persistence.ReportRepository;
import hk.pawfect.review.persistence.ReviewRepository;
import hk.pawfect.review.api.ReviewViews;

import hk.pawfect.shared.Actor;
import hk.pawfect.booking.BookingRepository;
import hk.pawfect.verification.VerificationRepository;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.*;
import static hk.pawfect.review.api.ReviewViews.*;
@Service
public class AccountHistoryService {
    private final ReportFollowupRepository followups;
    private final AccountDirectory directory; private final BookingRepository bookings;
    private final ReviewRepository reviews; private final ReportRepository reports; private final VerificationRepository verification;
    private final AccountStatus status;
    public AccountHistoryService(AccountDirectory directory,BookingRepository bookings,ReviewRepository reviews,ReportRepository reports,VerificationRepository verification,AccountStatus status,ReportFollowupRepository followups) {
        this.followups=followups;this.directory=directory;this.bookings=bookings;this.reviews=reviews;this.reports=reports;this.verification=verification;this.status=status;
    }
    public History history(Actor actor,String id) {
        status.requireAdmin(actor);var person=directory.find(id);List<Activity> events=new ArrayList<>();
        var own=java.util.stream.Stream.concat(bookings.findByOwner(id).stream(),bookings.findBySitter(id).stream()).collect(java.util.stream.Collectors.toMap(hk.pawfect.booking.Booking::id,b->b,(a,b)->a)).values();
        for(var b:own) {
            String context=b.id()+": owner "+b.ownerId()+", sitter "+b.sitterId()+", "+b.startDate()+" to "+b.endDate()+". Current status: "+b.status();
            add(events,b.id()+":request","BOOKING",b.sentAt(),"Booking requested",context);
            add(events,b.id()+":confirm","BOOKING",b.confirmedAt(),"Booking confirmed",context);
            add(events,b.id()+":checkin","BOOKING",b.checkedInAt(),"Stay checked in",context);
            add(events,b.id()+":complete","BOOKING",b.completedAt(),"Stay completed",context);
            for(var t:b.transactions()) add(events,t.id(),"PAYMENT",t.createdAt(),t.kind().name(),context+". "+t.amount()+". Current status: "+t.status());
        }
        for(var review:reviews.findByOwnerIdOrSitterId(id,id)) if(review.ownerId.equals(id)||review.sitterId.equals(id)) {
            String details=review.bookingId+": "+review.rating+"/5. "+Objects.toString(review.comment,"");
            add(events,review.id,"REVIEW",review.createdAt,review.ownerId.equals(id)?"Review written":"Review received",details);
            add(events,review.id+":removed","REVIEW",review.removedAt,"Review removed",details+". Admin: "+review.removedBy);
        }
        for(var report:reports.findForHistory(id)) {
            if(report.reporterId.equals(id)||report.reportedUserId.equals(id)) add(events,report.id,"REPORT",report.createdAt,report.reporterId.equals(id)?"Report submitted":"Account or content reported",report.reason+": "+report.details);
            if(report.reporterId.equals(id)||report.reportedUserId.equals(id)||id.equals(report.resolvedBy)) add(events,report.id+":decision","REPORT",report.resolvedAt,"Investigation resolved",report.resolution+". "+report.decision+". Admin: "+report.resolvedBy);
        }
        for(var update:followups.findForHistory(id)) add(events,update.id,"REPORT",update.createdAt,"Additional report information",update.text+". Submitted by: "+update.authorId+". Report: "+update.reportId);
        for(var application:verification.findAll()) if(application.sitterId().equals(id)) {
            add(events,application.id(),"VERIFICATION",application.submittedAt(),"Verification submitted","Current status: "+application.status()+"; source: in-memory verification module.");
            add(events,application.id()+":decision","VERIFICATION",application.decidedAt(),"Verification decided",application.status().name());
        }
        events.sort(Comparator.comparing(Activity::at).reversed().thenComparing(Activity::id));
        return new History(new Person(id,person.name(),person.role(),status.suspended(id)),person.role(),status.suspended(id),own.size(),events,
          List.of("Bookings, payments, reviews, and reports are server records.","Verification records are currently in-memory and may reset on restart.","Messages: automatic review/report updates are persisted; ordinary chat, past sign-ins, and profile edits are not reconstructed."));
    }
    private void add(List<Activity> list,String id,String kind,Instant at,String title,String details) {if(at!=null) list.add(new Activity(id,kind,at,title,details));}
}
