package hk.pawfect.profile;

import hk.pawfect.account.ActivatedSitters;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.ForbiddenException;
import hk.pawfect.shared.Money;
import hk.pawfect.shared.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class SitterProfileService {

    private final SitterProfileRepository profiles;
    private final ActivatedSitters sitters;

    public SitterProfileService(SitterProfileRepository profiles, ActivatedSitters sitters) {
        this.profiles = profiles;
        this.sitters = sitters;
    }

    @Transactional(readOnly = true)
    public Optional<SitterProfile> show(Actor actor) {
        sitters.require(actor);
        return profiles.findBySitterId(actor.userId());
    }

    /** The sitter sees their own profile. An admin sees it while reviewing the application. */
    @Transactional(readOnly = true)
    public Optional<SitterProfile> showTo(Actor actor, String sitterId) {
        if (actor.role() != Role.ADMIN && !actor.is(Role.SITTER, sitterId)) {
            throw new ForbiddenException("You can't see this profile");
        }
        return profiles.findBySitterId(sitterId);
    }

    @Transactional
    public SitterProfile save(Actor actor, String districtId, String bio, List<String> skills, List<PetType> petTypes,
                              Money nightlyRate, int radiusKm) {
        sitters.require(actor);
        return profiles.save(SitterProfile.of(actor.userId(), districtId, bio, skills, petTypes, nightlyRate, radiusKm));
    }
}
