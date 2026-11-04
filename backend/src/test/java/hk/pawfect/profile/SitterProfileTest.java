package hk.pawfect.profile;

import hk.pawfect.shared.Money;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SitterProfileTest {

    static final String BIO = "I look after dogs and cats in Tai Hang, including overnight stays and midday walks.";

    @Test
    void aCompleteProfileKeepsTheFieldsTheFormSends() {
        SitterProfile profile = SitterProfile.of("ivy", "tai-hang", "  " + BIO + "  ",
                List.of(" Overnight stays ", "", "Overnight stays"), List.of(PetType.DOG, PetType.DOG),
                Money.hkd(8_000), 5);

        assertThat(profile.bio()).isEqualTo(BIO);
        assertThat(profile.skills()).containsExactly("Overnight stays");
        assertThat(profile.petTypes()).containsExactly(PetType.DOG);
        assertThat(profile.nightlyRate()).isEqualTo(Money.hkd(8_000));
    }

    @Test
    void eachLimitIsNamed() {
        assertThatThrownBy(() -> profile("no-such-district", BIO, List.of("Walks"), List.of(PetType.CAT), 8_000, 5))
                .hasMessage(SitterProfile.DISTRICT);
        assertThatThrownBy(() -> profile("tai-hang", "Too short", List.of("Walks"), List.of(PetType.CAT), 8_000, 5))
                .hasMessage(SitterProfile.BIO);
        assertThatThrownBy(() -> profile("tai-hang", BIO, List.of("  "), List.of(PetType.CAT), 8_000, 5))
                .hasMessage(SitterProfile.SKILLS);
        assertThatThrownBy(() -> profile("tai-hang", BIO, List.of("Walks"), List.of(), 8_000, 5))
                .hasMessage(SitterProfile.PETS);
        assertThatThrownBy(() -> profile("tai-hang", BIO, List.of("Walks"), List.of(PetType.CAT), 4_999, 5))
                .hasMessage(SitterProfile.RATE);
        assertThatThrownBy(() -> profile("tai-hang", BIO, List.of("Walks"), List.of(PetType.CAT), 8_000, 21))
                .hasMessage(SitterProfile.RADIUS);
    }

    private static SitterProfile profile(String district, String bio, List<String> skills, List<PetType> pets,
                                         long rateMinor, int radius) {
        return SitterProfile.of("ivy", district, bio, skills, pets, Money.hkd(rateMinor), radius);
    }
}
