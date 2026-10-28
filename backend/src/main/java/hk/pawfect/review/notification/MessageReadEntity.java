package hk.pawfect.review.notification;
import jakarta.persistence.*;import java.time.Instant;
@Entity @Table(name="pf_message_reads",uniqueConstraints=@UniqueConstraint(columnNames={"message_id","user_id"}))
public class MessageReadEntity {
 @Id public String id;
 @Column(nullable=false) public String messageId;
 @Column(nullable=false) public String userId;
 @Column(nullable=false) public Instant readAt;
}
