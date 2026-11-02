package hk.pawfect.review.persistence;

public interface ReportRepository extends org.springframework.data.jpa.repository.JpaRepository<ReportEntity, String> {
    @org.springframework.data.jpa.repository.Query("select r from ReportEntity r where (:admin=true or r.reporterId=:userId or r.reportedUserId=:userId) and (:status is null or r.status=:status) and (:target is null or r.reportedUserId=:target)")
    org.springframework.data.domain.Page<ReportEntity> findVisible(boolean admin,String userId,String status,String target,org.springframework.data.domain.Pageable pageable);
    @org.springframework.data.jpa.repository.Query("select count(r) from ReportEntity r where (:admin=true or r.reporterId=:userId or r.reportedUserId=:userId) and r.status=:status and (:target is null or r.reportedUserId=:target)")
    long countVisible(boolean admin,String userId,String status,String target);
    @org.springframework.data.jpa.repository.Query("select r from ReportEntity r where r.reporterId=:id or r.reportedUserId=:id or r.resolvedBy=:id")
    java.util.List<ReportEntity> findForHistory(String id);
    boolean existsByOpenKey(String openKey);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from ReportEntity r where r.id = :id")
    java.util.Optional<ReportEntity> lockById(String id);
}
