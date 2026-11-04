package hk.pawfect.review.persistence;
import jakarta.persistence.*;import java.time.Instant;
@Entity @Table(name="pf_report_followups")
public class ReportFollowupEntity {
 @Id public String id;
 @Column(nullable=false) public String reportId;
 @Column(nullable=false) public String authorId;
 @Column(nullable=false,length=3000) public String text;
 @Column(nullable=false,length=64) public String requestHash;
 @Column(nullable=false) public Instant createdAt;
}
