package hk.pawfect.profile.persistence;

import hk.pawfect.profile.SitterProfile;
import hk.pawfect.shared.Money;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

@Component
public class SitterProfileMapper {

    public SitterProfileEntity toEntity(SitterProfile profile) {
        SitterProfileEntity entity = new SitterProfileEntity();
        entity.setSitterId(profile.sitterId());
        entity.setDistrictId(profile.districtId());
        entity.setBio(profile.bio());
        entity.setSkills(new ArrayList<>(profile.skills()));
        entity.setPetTypes(new ArrayList<>(profile.petTypes()));
        entity.setNightlyRateMinor(profile.nightlyRate().amountMinor());
        entity.setRadiusKm(profile.radiusKm());
        return entity;
    }

    public SitterProfile toDomain(SitterProfileEntity entity) {
        return SitterProfile.of(entity.getSitterId(), entity.getDistrictId(), entity.getBio(), entity.getSkills(),
                entity.getPetTypes(), Money.hkd(entity.getNightlyRateMinor()), entity.getRadiusKm());
    }
}
