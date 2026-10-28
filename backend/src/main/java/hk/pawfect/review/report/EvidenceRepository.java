package hk.pawfect.review.report;
import hk.pawfect.review.review.ReviewViews;


public interface EvidenceRepository extends org.springframework.data.jpa.repository.JpaRepository<EvidenceEntity, String> {
    @org.springframework.data.jpa.repository.Query("select new hk.pawfect.review.review.ReviewViews$EvidenceView(e.id,e.name,e.type,e.size) from EvidenceEntity e where e.reportId = :reportId and e.followupId is null")
    java.util.List<ReviewViews.EvidenceView> findMetadataByReportId(String reportId);
    long countByReportId(String reportId);
    @org.springframework.data.jpa.repository.Query("select new hk.pawfect.review.review.ReviewViews$EvidenceView(e.id,e.name,e.type,e.size) from EvidenceEntity e where e.followupId=:followupId")
    java.util.List<ReviewViews.EvidenceView> findMetadataByFollowupId(String followupId);
}
