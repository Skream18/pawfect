package hk.pawfect.profile;

import hk.pawfect.shared.Money;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/** A sitter's professional profile (Create/Update Sitter Profile). One row per sitter. */
public final class SitterProfile {

    public static final String DISTRICT = "Choose the district you live in.";
    public static final String BIO = "Write a few sentences about yourself, at least 40 characters.";
    public static final String SKILLS = "Add at least one skill.";
    public static final String PETS = "Choose at least one kind of pet.";
    public static final String RATE = "Set a nightly rate between HK$ 50 and HK$ 2,000.";
    public static final String RADIUS = "Set a distance between 1 and 20 km.";

    static final int MIN_BIO = 40;
    static final long MIN_RATE_MINOR = 5_000;
    static final long MAX_RATE_MINOR = 200_000;

    private final String sitterId;
    private final String districtId;
    private final String bio;
    private final List<String> skills;
    private final List<PetType> petTypes;
    private final Money nightlyRate;
    private final int radiusKm;

    private SitterProfile(String sitterId, String districtId, String bio, List<String> skills, List<PetType> petTypes,
                          Money nightlyRate, int radiusKm) {
        if (sitterId == null || sitterId.isBlank()) throw new IllegalArgumentException("A profile needs a sitter");
        this.sitterId = sitterId;
        if (!Districts.contains(districtId)) throw new IllegalArgumentException(DISTRICT);
        this.districtId = districtId;
        String trimmedBio = bio == null ? "" : bio.trim();
        if (trimmedBio.length() < MIN_BIO) throw new IllegalArgumentException(BIO);
        this.bio = trimmedBio;
        this.skills = cleanSkills(skills);
        this.petTypes = cleanPets(petTypes);
        if (nightlyRate == null || nightlyRate.amountMinor() < MIN_RATE_MINOR || nightlyRate.amountMinor() > MAX_RATE_MINOR) {
            throw new IllegalArgumentException(RATE);
        }
        this.nightlyRate = nightlyRate;
        if (radiusKm < 1 || radiusKm > 20) throw new IllegalArgumentException(RADIUS);
        this.radiusKm = radiusKm;
    }

    public static SitterProfile of(String sitterId, String districtId, String bio, List<String> skills,
                                   List<PetType> petTypes, Money nightlyRate, int radiusKm) {
        return new SitterProfile(sitterId, districtId, bio, skills, petTypes, nightlyRate, radiusKm);
    }

    private static List<String> cleanSkills(List<String> skills) {
        if (skills == null) throw new IllegalArgumentException(SKILLS);
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String skill : skills) {
            if (skill == null) continue;
            String trimmed = skill.trim();
            if (!trimmed.isEmpty()) unique.add(trimmed);
        }
        if (unique.isEmpty()) throw new IllegalArgumentException(SKILLS);
        return List.copyOf(unique);
    }

    private static List<PetType> cleanPets(List<PetType> petTypes) {
        if (petTypes == null || petTypes.stream().allMatch(Objects::isNull)) {
            throw new IllegalArgumentException(PETS);
        }
        LinkedHashSet<PetType> unique = new LinkedHashSet<>();
        for (PetType type : petTypes) {
            if (type != null) unique.add(type);
        }
        if (unique.isEmpty()) throw new IllegalArgumentException(PETS);
        return List.copyOf(unique);
    }

    public String sitterId() {
        return sitterId;
    }

    public String districtId() {
        return districtId;
    }

    public String bio() {
        return bio;
    }

    public List<String> skills() {
        return skills;
    }

    public List<PetType> petTypes() {
        return petTypes;
    }

    public Money nightlyRate() {
        return nightlyRate;
    }

    public int radiusKm() {
        return radiusKm;
    }
}
