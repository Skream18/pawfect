package hk.pawfect.review.notification;
import jakarta.persistence.*;import java.time.Instant;
@Entity @Table(name="pf_messages")
public class MessageEntity {
 @Id public String id;
 @Column(nullable=false) public String userId;
 public String senderUserId; public String reportId; public String reviewId;
 @Column(nullable=false,length=5000) public String text;
 @Column(nullable=false) public Instant createdAt;
}
