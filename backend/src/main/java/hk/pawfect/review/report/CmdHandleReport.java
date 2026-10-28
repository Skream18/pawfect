package hk.pawfect.review.report;
import hk.pawfect.review.review.ReviewViews;

@org.springframework.stereotype.Component
public class CmdHandleReport {
    private final ReportDecisionService service;
    public CmdHandleReport(ReportDecisionService service) { this.service=service; }
    public void execute(hk.pawfect.shared.Actor actor, String id, ReviewViews.ResolveRequest input) { service.resolve(actor,id,input); }
}
