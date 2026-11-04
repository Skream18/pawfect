package hk.pawfect.review.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="pf_reviews")
public class ReviewEntity {
    @Id public String id;
    @Column(nullable=false, unique=true) public String bookingId;
    @Column(nullable=false) public String ownerId;
    @Column(nullable=false) public String sitterId;
    @Column(nullable=false) public int rating;
    @Column(length=3000) public String comment;
    @Column(nullable=false) public Instant createdAt;
    public Instant removedAt;
    public String removedBy;
}
