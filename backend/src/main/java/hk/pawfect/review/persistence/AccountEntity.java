package hk.pawfect.review.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity(name="ReviewAccountStatus")
@Table(name="pf_account_status")
public class AccountEntity {
    @Id public String id;
    @Column(nullable=false) public boolean suspended;
}
