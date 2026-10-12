package hk.pawfect.statemachine;

import hk.pawfect.shared.Actor;

/** Everything a rule's guard may look at when deciding whether an action is allowed right now. */
public interface Situation {

    Actor actor();

    /** Whether the actor takes part in this booking or application at all (e.g. is its owner or sitter). */
    boolean actorIsParty();
}
