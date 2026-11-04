package hk.pawfect.review.report;
import hk.pawfect.review.persistence.ReportEntity;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.api.ReviewViews;

import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import static hk.pawfect.review.api.ReviewViews.*;
@Component
public class ReportFactory {
    public ReportEntity create(String reporter, String target, String reviewId, Reason reason, String details, Instant at) {
        if (reason==null || details==null || details.isBlank() || details.trim().length()>3000) throw ReviewProblem.bad("Choose a reason and provide 1 to 3,000 characters of details.");
        ReportEntity report=new ReportEntity(); report.id=UUID.randomUUID().toString(); report.reporterId=reporter;
        report.reportedUserId=target; report.reviewId=reviewId; report.reason=reason.name(); report.details=details.trim();
        report.createdAt=at; report.status="PENDING";
        report.openKey=reporter+":"+(reviewId==null ? "user:"+target : "review:"+reviewId);
        return report;
    }
}
