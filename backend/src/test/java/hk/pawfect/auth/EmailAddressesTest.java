package hk.pawfect.auth;

import hk.pawfect.auth.user.EmailAddresses;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** One canonical form per email address, and the shapes that are refused. */
class EmailAddressesTest {

    @Test
    void trimsAndLowercases() {
        assertThat(EmailAddresses.normalize("  Mei.Chan@Example.COM ")).isEqualTo("mei.chan@example.com");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "mei", "mei@", "@example.com", "mei@example", "mei chan@example.com",
            "mei@@example.com", "mei@example.c"})
    void refusesMalformedAddresses(String raw) {
        assertInvalid(raw);
    }

    @Test
    void refusesAMissingAddress() {
        assertInvalid(null);
    }

    @Test
    void refusesAddressesLongerThan254Characters() {
        assertInvalid("a".repeat(64) + "@" + "b".repeat(190) + ".com");
    }

    @Test
    void makesAFriendlyDefaultName() {
        assertThat(EmailAddresses.nameFrom("mei.chan@x.hk")).isEqualTo("Mei Chan");
        assertThat(EmailAddresses.nameFrom("ka_ho+pets@x.hk")).isEqualTo("Ka Ho Pets");
        assertThat(EmailAddresses.nameFrom("___@x.hk")).isEqualTo("Pawfect user");
    }

    private static void assertInvalid(String raw) {
        assertThatThrownBy(() -> EmailAddresses.normalize(raw))
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo("INVALID_EMAIL"));
    }
}
