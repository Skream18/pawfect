package hk.pawfect.verification;

import hk.pawfect.shared.Actor;
import hk.pawfect.statemachine.Situation;

import java.time.Instant;

public record VerificationSituation(VerificationApplication application, Actor actor, Instant now)
        implements Situation {

    /** Sitters may only act on their own application; any admin may claim one, after which claim guards apply. */
    @Override
    public boolean actorIsParty() {
        return switch (actor.role()) {
            case SITTER -> actor.userId().equals(application.sitterId());
            case ADMIN -> true;
            case OWNER -> false;
        };
    }

    public boolean actorIsClaimingAdmin() {
        return actor.userId().equals(application.claimedBy());
    }
}
