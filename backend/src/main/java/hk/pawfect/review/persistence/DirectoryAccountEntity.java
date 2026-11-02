package hk.pawfect.review.persistence;
import jakarta.persistence.*;
/** Read-only view combining registered accounts and persisted legacy identities; no login secrets. */
@Entity @Table(name="pf_directory_accounts") @org.hibernate.annotations.Immutable
public class DirectoryAccountEntity {
 @Id public String id;
 @Column(nullable=false) public String name;
 @Column(nullable=false) public String role;
 public String email;
}
