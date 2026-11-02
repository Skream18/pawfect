package hk.pawfect.review.command;
import hk.pawfect.review.service.ReportSubmissionService;
import hk.pawfect.review.api.ReviewViews;

@org.springframework.stereotype.Component
public class CmdSubmitReport {
    private final ReportSubmissionService service;
    public CmdSubmitReport(ReportSubmissionService service) { this.service=service; }
    public ReviewViews.ReportView execute(hk.pawfect.shared.Actor actor, ReviewViews.ReportRequest input) { return service.submit(actor,input); }
}
