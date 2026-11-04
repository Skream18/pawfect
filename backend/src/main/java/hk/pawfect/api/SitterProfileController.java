package hk.pawfect.api;

import hk.pawfect.profile.PetType;
import hk.pawfect.profile.SitterProfile;
import hk.pawfect.profile.SitterProfileService;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Money;
import hk.pawfect.verification.VerificationRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sitter-profile")
public class SitterProfileController {

    private final SitterProfileService profiles;
    private final VerificationRepository applications;
    private final ActorResolver actors;

    public SitterProfileController(SitterProfileService profiles, VerificationRepository applications,
                                   ActorResolver actors) {
        this.profiles = profiles;
        this.applications = applications;
        this.actors = actors;
    }

    @GetMapping
    @Operation(operationId = "getSitterProfile", summary = "The signed-in sitter's professional profile, if they have one")
    public ResponseEntity<SitterProfileView> get(
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        return profiles.show(actor)
                .map(profile -> ResponseEntity.ok(view(profile)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/{sitterId}")
    @Operation(operationId = "getApplicantProfile", summary = "A sitter's profile, for that sitter or a reviewing admin")
    public ResponseEntity<SitterProfileView> getFor(
            @PathVariable String sitterId,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        return profiles.showTo(actor, sitterId)
                .map(profile -> ResponseEntity.ok(view(profile)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping
    @Operation(operationId = "saveSitterProfile", summary = "Create/Update Sitter Profile")
    public SitterProfileView save(
            @RequestBody SitterProfileRequest request,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        SitterProfile saved = profiles.save(actor, request.districtId(), request.bio(), request.skills(),
                request.petTypes(), request.nightlyRate(), request.radiusKm());
        return view(saved);
    }

    private SitterProfileView view(SitterProfile profile) {
        boolean documentsRequired = applications.findBySitter(profile.sitterId()).isEmpty();
        return SitterProfileView.of(profile, documentsRequired);
    }

    public record SitterProfileRequest(
            String districtId,
            String bio,
            List<String> skills,
            List<PetType> petTypes,
            Money nightlyRate,
            int radiusKm) {
    }
}
