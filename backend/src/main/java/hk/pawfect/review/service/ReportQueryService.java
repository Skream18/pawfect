package hk.pawfect.review.service;
import hk.pawfect.review.persistence.EvidenceRepository;
import hk.pawfect.review.persistence.ReportEntity;
import hk.pawfect.review.persistence.ReportRepository;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.notification.NotificationText;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.api.ReviewViews;

import hk.pawfect.shared.*;import hk.pawfect.booking.BookingRepository;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;import java.time.Clock;import java.util.*;import static hk.pawfect.review.api.ReviewViews.*;
@Service @Transactional(readOnly=true) public class ReportQueryService {
 private final ReportRepository reports;private final EvidenceRepository evidence;private final AccountDirectory directory;
 public ReportQueryService(ReportRepository reports,EvidenceRepository evidence,AccountDirectory directory){this.reports=reports;this.evidence=evidence;this.directory=directory;}
 public List<ReportView> list(Actor actor){return page(actor,null,null,0,100).items();}
 public ReportPage page(Actor actor,Status status,String target,int page,int size){
  boolean admin=actor.role()==Role.ADMIN;if(target!=null&&!admin)throw ReviewProblem.forbidden("Account investigation filters are admin-only.");
  var request=ReviewViews.pageRequest(page,size).withSort(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("createdAt"),org.springframework.data.domain.Sort.Order.desc("id")));
  var result=reports.findVisible(admin,actor.userId(),status==null?null:status.name(),target,request);
  return new ReportPage(result.getContent().stream().map(r->privateView(r,actor)).toList(),result.getTotalElements(),reports.countVisible(admin,actor.userId(),"PENDING",target),reports.countVisible(admin,actor.userId(),"RESOLVED",target),page,size,result.hasNext());
 }
    private ReportView privateView(ReportEntity r,Actor actor) {
        if(actor.role()==Role.ADMIN || r.reporterId.equals(actor.userId())) return view(r);
        return new ReportView(r.id,"","Private",r.reportedUserId,directory.find(r.reportedUserId).name(),r.reviewId,r.reviewText,r.rating,
            Reason.valueOf(r.reason),NotificationText.allegation(r),r.createdAt,Status.valueOf(r.status),r.resolution==null?null:Resolution.valueOf(r.resolution),
            r.decision,r.resolvedAt,null,r.reviewRemoved,List.of());
    }
    public ReportView view(ReportEntity r) {
        var files=evidence.findMetadataByReportId(r.id);
        return new ReportView(r.id,r.reporterId,directory.find(r.reporterId).name(),r.reportedUserId,directory.find(r.reportedUserId).name(),r.reviewId,r.reviewText,r.rating,Reason.valueOf(r.reason),r.details,r.createdAt,Status.valueOf(r.status),r.resolution==null ? null : Resolution.valueOf(r.resolution),r.decision,r.resolvedAt,r.resolvedBy,r.reviewRemoved,files);
    }
}
