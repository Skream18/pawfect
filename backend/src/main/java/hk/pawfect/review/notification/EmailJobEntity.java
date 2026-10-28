package hk.pawfect.review.notification;
import jakarta.persistence.*;import java.time.Instant;
@Entity @Table(name="pf_email_jobs",uniqueConstraints=@UniqueConstraint(columnNames={"message_id","user_id"}))
public class EmailJobEntity {
 @Id public String id;
 @Column(nullable=false) public String messageId;
 @Column(nullable=false) public String userId;
 @Column(nullable=false) public String subject;
 @Column(nullable=false) public String status;
 @Column(nullable=false) public int attempts;
 public Instant nextAttemptAt;
 @Column(length=300) public String lastError;
}
