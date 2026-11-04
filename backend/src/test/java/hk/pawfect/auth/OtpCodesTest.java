package hk.pawfect.auth;

import hk.pawfect.auth.config.AuthKeys;
import hk.pawfect.auth.otp.OtpChallenge;
import hk.pawfect.auth.otp.OtpCodes;
import hk.pawfect.auth.otp.OtpPurpose;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Code generation, code checking and tickets, without Spring or a database. */
class OtpCodesTest {

    private final OtpCodes codes = new OtpCodes(new AuthKeys(AuthTestProperties.defaults()), AuthTestProperties.defaults());

    @Test
    void generatesSixDigitCodesThatVary() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            String code = codes.generate();
            assertThat(code).matches("\\d{6}");
            seen.add(code);
        }
        assertThat(seen).hasSizeGreaterThan(150);
    }

    @Test
    void acceptsOnlyTheCodeThatWasSent() {
        OtpChallenge challenge = challengeFor("123456");

        assertThat(codes.matches(challenge, "123456")).isTrue();
        assertThat(codes.matches(challenge, "123457")).isFalse();
        assertThat(codes.matches(challenge, "12345")).isFalse();
        assertThat(codes.matches(challenge, "12345a")).isFalse();
        assertThat(codes.matches(challenge, null)).isFalse();
    }

    @Test
    void aCodeOnlyCountsForItsOwnEmailAndPurpose() {
        String base = codes.hash("otp_1", "mei@example.com", OtpPurpose.REGISTER, "123456");

        assertThat(codes.hash("otp_1", "mei@example.com", OtpPurpose.REGISTER, "123456")).isEqualTo(base);
        assertThat(codes.hash("otp_1", "ka.ho@example.com", OtpPurpose.REGISTER, "123456")).isNotEqualTo(base);
        assertThat(codes.hash("otp_1", "mei@example.com", OtpPurpose.RESET_PASSWORD, "123456")).isNotEqualTo(base);
        assertThat(codes.hash("otp_2", "mei@example.com", OtpPurpose.REGISTER, "123456")).isNotEqualTo(base);
        assertThat(base).doesNotContain("123456");
    }

    @Test
    void ticketsAreRandomAndOnlyTheirHashIsKept() {
        String first = codes.newTicket();
        String second = codes.newTicket();

        assertThat(first).matches("[A-Za-z0-9_-]{43}").isNotEqualTo(second);
        assertThat(codes.hashTicket(first)).isEqualTo(codes.hashTicket(first)).isNotEqualTo(first);
        assertThat(codes.hashTicket(first)).isNotEqualTo(codes.hashTicket(second));
    }

    @Test
    void refusesAnUnsafeCodeLength() {
        assertThatThrownBy(() -> new OtpCodes(new AuthKeys(AuthTestProperties.defaults()), AuthTestProperties.withOtpLength(3)))
                .isInstanceOf(IllegalStateException.class);
    }

    private OtpChallenge challengeFor(String code) {
        Instant now = Instant.now();
        String id = "otp_test";
        String email = "mei@example.com";
        return new OtpChallenge(id, email, OtpPurpose.REGISTER, codes.hash(id, email, OtpPurpose.REGISTER, code),
                Role.OWNER, now, now.plusSeconds(600), now.plusSeconds(30));
    }
}
