package hk.pawfect.review.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="pf_evidence")
public class EvidenceEntity {
    @Id public String id;
    @Column(nullable=false) public String reportId;
    public String followupId;
    @Column(nullable=false, length=200) public String name;
    @Column(nullable=false) public String type;
    @Column(nullable=false) public int size;
    @Column(nullable=false, columnDefinition="bytea") public byte[] content;
}
