package hk.pawfect.review.notification;
import java.util.List;
public interface MessageReadRepository extends org.springframework.data.jpa.repository.JpaRepository<MessageReadEntity,String> {
 List<MessageReadEntity> findByUserId(String userId);
}
