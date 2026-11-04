package hk.pawfect.review.command;
import hk.pawfect.review.service.ReportDecisionService;
import hk.pawfect.review.api.ReviewViews;

@org.springframework.stereotype.Component
public class CmdHandleReport {
    private final ReportDecisionService service;
    public CmdHandleReport(ReportDecisionService service) { this.service=service; }
    public void execute(hk.pawfect.shared.Actor actor, String id, ReviewViews.ResolveRequest input) { service.resolve(actor,id,input); }
}
