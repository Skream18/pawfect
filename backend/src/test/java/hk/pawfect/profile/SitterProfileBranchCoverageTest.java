package hk.pawfect.profile;

import hk.pawfect.shared.Money;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Every limit on the sitter profile, at and just past its edge. */
class SitterProfileBranchCoverageTest {

    static final String BIO = SitterProfileTest.BIO;

    @Test
    void aProfileNeedsASitter() {
        assertThatThrownBy(() -> build(null, "tai-hang", BIO, List.of("Walks"), List.of(PetType.CAT), 8_000, 5))
                .hasMessage("A profile needs a sitter");
        assertThatThrownBy(() -> build("  ", "tai-hang", BIO, List.of("Walks"), List.of(PetType.CAT), 8_000, 5))
                .hasMessage("A profile needs a sitter");
    }

    @Test
    void aMissingDistrictOrBioIsRefused() {
        assertThatThrownBy(() -> build("ivy", null, BIO, List.of("Walks"), List.of(PetType.CAT), 8_000, 5))
                .hasMessage(SitterProfile.DISTRICT);
        assertThatThrownBy(() -> build("ivy", "tai-hang", null, List.of("Walks"), List.of(PetType.CAT), 8_000, 5))
                .hasMessage(SitterProfile.BIO);
        assertThatThrownBy(() -> build("ivy", "tai-hang", "x".repeat(39), List.of("Walks"), List.of(PetType.CAT), 8_000, 5))
                .hasMessage(SitterProfile.BIO);
        assertThat(build("ivy", "tai-hang", "x".repeat(40), List.of("Walks"), List.of(PetType.CAT), 8_000, 5).bio())
                .hasSize(40);
    }

    @Test
    void skillsMustContainSomethingAfterCleaning() {
        List<String> onlyNulls = new ArrayList<>(Arrays.asList(null, null));
        List<String> mixed = new ArrayList<>(Arrays.asList(null, " Walks ", "Walks", "Grooming"));

        assertThatThrownBy(() -> build("ivy", "tai-hang", BIO, null, List.of(PetType.CAT), 8_000, 5))
                .hasMessage(SitterProfile.SKILLS);
        assertThatThrownBy(() -> build("ivy", "tai-hang", BIO, List.of(), List.of(PetType.CAT), 8_000, 5))
                .hasMessage(SitterProfile.SKILLS);
        assertThatThrownBy(() -> build("ivy", "tai-hang", BIO, onlyNulls, List.of(PetType.CAT), 8_000, 5))
                .hasMessage(SitterProfile.SKILLS);
        assertThat(build("ivy", "tai-hang", BIO, mixed, List.of(PetType.CAT), 8_000, 5).skills())
                .containsExactly("Walks", "Grooming");
    }

    @Test
    void petTypesMustContainSomethingAfterCleaning() {
        List<PetType> onlyNulls = new ArrayList<>(Arrays.asList(null, null));
        List<PetType> mixed = new ArrayList<>(Arrays.asList(null, PetType.CAT, PetType.DOG, PetType.CAT));

        assertThatThrownBy(() -> build("ivy", "tai-hang", BIO, List.of("Walks"), null, 8_000, 5))
                .hasMessage(SitterProfile.PETS);
        assertThatThrownBy(() -> build("ivy", "tai-hang", BIO, List.of("Walks"), onlyNulls, 8_000, 5))
                .hasMessage(SitterProfile.PETS);
        assertThat(build("ivy", "tai-hang", BIO, List.of("Walks"), mixed, 8_000, 5).petTypes())
                .containsExactly(PetType.CAT, PetType.DOG);
    }

    @Test
    void theRateAndRadiusAreInclusiveAtBothEnds() {
        assertThatThrownBy(() -> profileWith(null, 5)).hasMessage(SitterProfile.RATE);
        assertThatThrownBy(() -> profileWith(Money.hkd(4_999), 5)).hasMessage(SitterProfile.RATE);
        assertThatThrownBy(() -> profileWith(Money.hkd(200_001), 5)).hasMessage(SitterProfile.RATE);
        assertThat(profileWith(Money.hkd(5_000), 1).radiusKm()).isEqualTo(1);
        assertThat(profileWith(Money.hkd(200_000), 20).radiusKm()).isEqualTo(20);
        assertThatThrownBy(() -> profileWith(Money.hkd(8_000), 0)).hasMessage(SitterProfile.RADIUS);
        assertThatThrownBy(() -> profileWith(Money.hkd(8_000), 21)).hasMessage(SitterProfile.RADIUS);
    }

    @Test
    void districtsMatchByExactId() {
        assertThat(Districts.contains("tai-hang")).isTrue();
        assertThat(Districts.contains("Tai-Hang")).isFalse();
        assertThat(Districts.contains(null)).isFalse();
    }

    private static SitterProfile profileWith(Money rate, int radiusKm) {
        return SitterProfile.of("ivy", "tai-hang", BIO, List.of("Walks"), List.of(PetType.CAT), rate, radiusKm);
    }

    private static SitterProfile build(String sitter, String district, String bio, List<String> skills,
                                       List<PetType> pets, long rate, int radiusKm) {
        return SitterProfile.of(sitter, district, bio, skills, pets, Money.hkd(rate), radiusKm);
    }
}
