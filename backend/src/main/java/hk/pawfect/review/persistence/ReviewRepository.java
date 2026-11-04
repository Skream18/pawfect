package hk.pawfect.review.persistence;

public interface ReviewRepository extends org.springframework.data.jpa.repository.JpaRepository<ReviewEntity, String> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from ReviewEntity r where r.id=:id")
    java.util.Optional<ReviewEntity> lockForRemoval(String id);
    java.util.List<ReviewEntity> findByOwnerIdOrSitterId(String ownerId,String sitterId);
    java.util.Optional<ReviewEntity> findByBookingId(String bookingId);
    java.util.List<ReviewEntity> findBySitterIdAndRemovedAtIsNullOrderByCreatedAtDesc(String sitterId);
}
