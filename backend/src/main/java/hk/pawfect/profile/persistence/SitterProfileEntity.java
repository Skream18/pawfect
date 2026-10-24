package hk.pawfect.profile.persistence;

import hk.pawfect.profile.PetType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sitter_profiles")
public class SitterProfileEntity {

    @Id
    private String sitterId;

    @Column(nullable = false)
    private String districtId;

    @Column(nullable = false, length = 4000)
    private String bio;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sitter_profile_skills", joinColumns = @JoinColumn(name = "sitter_id"))
    @OrderColumn(name = "skill_order")
    @Column(name = "skill", nullable = false)
    private List<String> skills = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sitter_profile_pet_types", joinColumns = @JoinColumn(name = "sitter_id"))
    @OrderColumn(name = "pet_type_order")
    @Enumerated(EnumType.STRING)
    @Column(name = "pet_type", nullable = false)
    private List<PetType> petTypes = new ArrayList<>();

    @Column(nullable = false)
    private long nightlyRateMinor;

    @Column(nullable = false)
    private int radiusKm;

    protected SitterProfileEntity() {
    }

    public String getSitterId() {
        return sitterId;
    }

    public void setSitterId(String sitterId) {
        this.sitterId = sitterId;
    }

    public String getDistrictId() {
        return districtId;
    }

    public void setDistrictId(String districtId) {
        this.districtId = districtId;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public List<String> getSkills() {
        return skills;
    }

    public void setSkills(List<String> skills) {
        this.skills = skills;
    }

    public List<PetType> getPetTypes() {
        return petTypes;
    }

    public void setPetTypes(List<PetType> petTypes) {
        this.petTypes = petTypes;
    }

    public long getNightlyRateMinor() {
        return nightlyRateMinor;
    }

    public void setNightlyRateMinor(long nightlyRateMinor) {
        this.nightlyRateMinor = nightlyRateMinor;
    }

    public int getRadiusKm() {
        return radiusKm;
    }

    public void setRadiusKm(int radiusKm) {
        this.radiusKm = radiusKm;
    }
}
