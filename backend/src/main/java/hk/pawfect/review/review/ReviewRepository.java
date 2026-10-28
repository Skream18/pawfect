package hk.pawfect.review.review;

public interface ReviewRepository extends org.springframework.data.jpa.repository.JpaRepository<ReviewEntity, String> {
    java.util.List<ReviewEntity> findByOwnerIdOrSitterId(String ownerId,String sitterId);
    java.util.Optional<ReviewEntity> findByBookingId(String bookingId);
    java.util.List<ReviewEntity> findBySitterIdAndRemovedAtIsNullOrderByCreatedAtDesc(String sitterId);
}
