package hk.pawfect.auth.otp;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, String> {

    Optional<OtpChallenge> findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(String email, OtpPurpose purpose, OtpStatus status);

    Optional<OtpChallenge> findByTicketHash(String ticketHash);

    List<OtpChallenge> findByEmailAndPurposeAndStatus(String email, OtpPurpose purpose, OtpStatus status);

    /** Codes sent to this address since {@code since}, for the hourly cap. */
    long countByEmailAndCreatedAtAfter(String email, Instant since);

    @Modifying
    @Query("delete from OtpChallenge c where c.createdAt < :cutoff")
    int deleteCreatedBefore(@Param("cutoff") Instant cutoff);
}
