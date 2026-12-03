package hk.pawfect.review.service;
import hk.pawfect.review.persistence.ReportRepository;
import hk.pawfect.review.persistence.AccountEntity;
import hk.pawfect.review.persistence.AccountRepository;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.notification.NotificationService;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.persistence.ReviewRepository;
import hk.pawfect.review.api.ReviewViews;

import hk.pawfect.shared.*;import hk.pawfect.booking.BookingRepository;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;import java.time.Clock;import java.util.*;import static hk.pawfect.review.api.ReviewViews.*;
@Service public class ReportDecisionService {
 private final ReportRepository reports;private final ReviewRepository reviews;private final AccountRepository accounts;private final Clock clock;private final AccountStatus access;private final NotificationService notifications;
 public ReportDecisionService(ReportRepository reports,ReviewRepository reviews,AccountRepository accounts,Clock clock,AccountStatus access,NotificationService notifications){this.reports=reports;this.reviews=reviews;this.accounts=accounts;this.clock=clock;this.access=access;this.notifications=notifications;}
    @Transactional
    public void resolve(Actor actor,String id,ResolveRequest input) {
        access.requireAdmin(actor);
        var report=reports.lockById(id).orElseThrow(() -> ReviewProblem.missing("Report not found."));
        if(!report.status.equals("PENDING")) throw ReviewProblem.conflict("This report has already been resolved.");
        if(input==null || input.resolution()==null || input.decision()==null || input.decision().isBlank() || input.decision().trim().length()>2000) throw ReviewProblem.bad("Select an outcome and provide 1 to 2,000 characters of explanation.");
        boolean remove=Boolean.TRUE.equals(input.removeReview()) || input.resolution()==Resolution.REMOVE_REVIEW;
        if(input.resolution()==Resolution.DISMISS && remove) throw ReviewProblem.bad("Dismissal cannot remove a review.");
        if(remove && report.reviewId==null) throw ReviewProblem.bad("This report has no review to remove.");
        if(remove) {var review=reviews.lockForRemoval(report.reviewId).orElseThrow(() -> ReviewProblem.missing("Review not found."));if(review.removedAt==null){review.removedAt=clock.instant();review.removedBy=actor.userId();reviews.save(review);}}
        if(input.resolution()==Resolution.SUSPEND) {var account=accounts.findById(report.reportedUserId).orElseGet(AccountEntity::new);account.id=report.reportedUserId;account.suspended=true;accounts.save(account);access.forget(account.id);}
        report.status="RESOLVED";report.resolution=input.resolution().name();report.decision=input.decision().trim();report.resolvedAt=clock.instant();report.resolvedBy=actor.userId();report.reviewRemoved=remove;report.openKey=null;reports.save(report);
        notifications.report(report,report.reporterId,"resolved");
        notifications.report(report,report.reportedUserId,"resolved");
    }
}
