package hk.pawfect.api;

import hk.pawfect.profile.PetType;
import hk.pawfect.profile.SitterProfile;
import hk.pawfect.shared.Money;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record SitterProfileView(
        @Schema(requiredMode = REQUIRED) String districtId,
        @Schema(requiredMode = REQUIRED) String bio,
        @Schema(requiredMode = REQUIRED) List<String> skills,
        @Schema(requiredMode = REQUIRED) List<PetType> petTypes,
        @Schema(requiredMode = REQUIRED) Money nightlyRate,
        @Schema(requiredMode = REQUIRED) int radiusKm,
        @Schema(requiredMode = REQUIRED, description = "True until the sitter submits verification documents")
        boolean documentsRequired) {

    static SitterProfileView of(SitterProfile profile, boolean documentsRequired) {
        return new SitterProfileView(profile.districtId(), profile.bio(), profile.skills(), profile.petTypes(),
                profile.nightlyRate(), profile.radiusKm(), documentsRequired);
    }
}
