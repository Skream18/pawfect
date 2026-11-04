package hk.pawfect.review.persistence;
import java.util.*;import org.springframework.data.jpa.repository.*;
@org.springframework.stereotype.Component("reviewMessageRepository")
public interface MessageRepository extends JpaRepository<MessageEntity,String> {
 @Query("select m from MessageEntity m where m.userId=:userId or m.senderUserId=:userId order by m.createdAt desc,m.id desc")
 List<MessageEntity> findVisibleTo(String userId);
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) @Query("select m from MessageEntity m where m.id=:id")
 Optional<MessageEntity> lockById(String id);
}
