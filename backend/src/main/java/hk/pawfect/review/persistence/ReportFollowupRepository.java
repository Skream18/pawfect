package hk.pawfect.review.persistence;
import org.springframework.data.domain.*;
public interface ReportFollowupRepository extends org.springframework.data.jpa.repository.JpaRepository<ReportFollowupEntity,String> {
 @org.springframework.data.jpa.repository.Query("select u from ReportFollowupEntity u,ReportEntity r where u.reportId=r.id and (r.reporterId=:id or r.reportedUserId=:id)")
 java.util.List<ReportFollowupEntity> findForHistory(String id);
 Page<ReportFollowupEntity> findByReportIdOrderByCreatedAtAscIdAsc(String reportId,Pageable pageable);
}
