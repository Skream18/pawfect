package hk.pawfect.review.notification;
import java.util.*;import java.time.Instant;import org.springframework.data.jpa.repository.*;import org.springframework.data.domain.Pageable;
public interface EmailJobRepository extends JpaRepository<EmailJobEntity,String> {
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) @Query("select j from EmailJobEntity j where j.id=:id")
 Optional<EmailJobEntity> lockById(String id);
 @Query("select j.id from EmailJobEntity j where j.id like 'v2:%' and j.status in ('PENDING','RETRY','WAITING_CONFIGURATION','WAITING_RECIPIENT') and j.attempts<5 and (j.nextAttemptAt is null or j.nextAttemptAt<=:now) order by j.nextAttemptAt asc,j.id asc")
 List<String> findDueIds(Instant now,Pageable pageable);
 List<EmailJobEntity> findByMessageIdIn(Collection<String> ids);
}
