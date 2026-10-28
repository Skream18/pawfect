package hk.pawfect.review.report;
import hk.pawfect.review.review.ReviewViews;

@org.springframework.stereotype.Component
public class CmdSubmitReport {
    private final ReportSubmissionService service;
    public CmdSubmitReport(ReportSubmissionService service) { this.service=service; }
    public ReviewViews.ReportView execute(hk.pawfect.shared.Actor actor, ReviewViews.ReportRequest input) { return service.submit(actor,input); }
}
