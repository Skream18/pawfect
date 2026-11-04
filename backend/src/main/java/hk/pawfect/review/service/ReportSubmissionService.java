package hk.pawfect.review.service;
import hk.pawfect.review.persistence.EvidenceRepository;
import hk.pawfect.review.persistence.ReportRepository;
import hk.pawfect.review.report.EvidenceValidator;
import hk.pawfect.review.report.ReportFactory;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.notification.NotificationService;
import hk.pawfect.review.persistence.ReviewEntity;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.persistence.ReviewRepository;
import hk.pawfect.review.api.ReviewViews;

import hk.pawfect.shared.*;import hk.pawfect.booking.BookingRepository;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;import java.time.Clock;import java.util.*;import static hk.pawfect.review.api.ReviewViews.*;
@Service public class ReportSubmissionService {
 private final ReportRepository reports;private final ReviewRepository reviews;private final EvidenceRepository evidence;private final AccountDirectory directory;private final AccountStatus status;private final ReportFactory factory;private final EvidenceValidator validator;private final hk.pawfect.booking.persistence.BookingJpaRepository bookings;private final Clock clock;private final NotificationService notifications;private final ReportQueryService queries;
 public ReportSubmissionService(ReportRepository reports,ReviewRepository reviews,EvidenceRepository evidence,AccountDirectory directory,AccountStatus status,ReportFactory factory,EvidenceValidator validator,hk.pawfect.booking.persistence.BookingJpaRepository bookings,Clock clock,NotificationService notifications,ReportQueryService queries){this.reports=reports;this.reviews=reviews;this.evidence=evidence;this.directory=directory;this.status=status;this.factory=factory;this.validator=validator;this.bookings=bookings;this.clock=clock;this.notifications=notifications;this.queries=queries;}
    @Transactional
    public ReportView submit(Actor actor,ReportRequest input) {
        status.requireActive(actor);
        if(actor.role()==Role.ADMIN) throw ReviewProblem.forbidden("Only owners and sitters may submit reports.");
        if(input==null || (input.reviewId()==null)==(input.userId()==null)) throw ReviewProblem.bad("Choose exactly one review or user.");
        directory.find(actor.userId());
        ReviewEntity review=input.reviewId()==null ? null : reviews.findById(input.reviewId()).filter(r -> r.removedAt==null).orElseThrow(() -> ReviewProblem.missing("Review not available."));
        String target=review==null ? input.userId() : review.ownerId;
        var account=directory.find(target);
        if(target.equals(actor.userId()) || account.role().equals("ADMIN")) throw ReviewProblem.bad("Choose another owner or sitter to report.");
        // Viewing a sitter profile is a valid context; owner targets need a shared booking or review context.
        if(review==null && !account.role().equals("SITTER") && !bookings.sharesBooking(actor.userId(),target)) throw ReviewProblem.forbidden("A shared booking or review context is required.");
        var report=factory.create(actor.userId(),target,input.reviewId(),input.reason(),input.details(),clock.instant());
        if(reports.existsByOpenKey(report.openKey)) throw ReviewProblem.conflict("An open report already exists for this item. Open it in My reports to add information or evidence.");
        var files=validator.validate(input.evidence(),report.id);
        if(review!=null) {report.reviewText=review.comment;report.rating=review.rating;}
        reports.saveAndFlush(report);evidence.saveAll(files);
        notifications.report(report,report.reporterId,"submitted");notifications.report(report,report.reportedUserId,"submitted");
        return queries.view(report);
    }
}
