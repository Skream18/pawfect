package hk.pawfect.review.account;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="pf_account_status")
public class AccountEntity {
    @Id public String id;
    @Column(nullable=false) public boolean suspended;
}
