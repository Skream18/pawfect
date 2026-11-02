package hk.pawfect.review.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="pf_reports")
public class ReportEntity {
    @Id public String id;
    @Column(nullable=false) public String reporterId;
    @Column(nullable=false) public String reportedUserId;
    public String reviewId;
    @Column(length=3000) public String reviewText;
    public Integer rating;
    @Column(nullable=false) public String reason;
    @Column(nullable=false, length=3000) public String details;
    @Column(nullable=false) public String status;
    public String resolution;
    @Column(length=2000) public String decision;
    public String resolvedBy;
    @Column(nullable=false) public boolean reviewRemoved;
    @Column(nullable=false) public Instant createdAt;
    public Instant resolvedAt;
    @Column(unique=true) public String openKey;
}
