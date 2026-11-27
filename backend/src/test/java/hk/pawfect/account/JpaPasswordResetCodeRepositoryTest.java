package hk.pawfect.account;

import hk.pawfect.account.persistence.JpaPasswordResetCodeRepository;
import hk.pawfect.account.persistence.PasswordResetCodeMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** A new request retires every code still waiting, and only those. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({PasswordResetCodeMapper.class, JpaPasswordResetCodeRepository.class})
class JpaPasswordResetCodeRepositoryTest {

    static final Instant NOW = Instant.parse("2026-11-01T02:00:00Z");

    @Autowired
    private PasswordResetCodeRepository codes;

    @Test
    void invalidatingConsumesEveryActiveCodeOfThatAccountOnly() {
        codes.save(PasswordResetCode.issue("mei", "hash-1", NOW, NOW.plusSeconds(600)));
        codes.save(PasswordResetCode.issue("mei", "hash-2", NOW.plusSeconds(60), NOW.plusSeconds(660)));
        codes.save(PasswordResetCode.issue("ivy", "hash-3", NOW, NOW.plusSeconds(600)));

        assertThat(codes.findActive("mei")).get().extracting(PasswordResetCode::codeHash).isEqualTo("hash-2");

        codes.invalidateActive("mei");

        assertThat(codes.findActive("mei")).isEmpty();
        assertThat(codes.findActive("ivy")).isPresent();
    }

    @Test
    void invalidatingWhenNothingIsActiveChangesNothing() {
        codes.invalidateActive("nobody");

        assertThat(codes.findActive("nobody")).isEmpty();
    }
}
