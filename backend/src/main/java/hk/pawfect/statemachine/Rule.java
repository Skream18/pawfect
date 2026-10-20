package hk.pawfect.statemachine;

import hk.pawfect.shared.Role;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * One permitted move: who may take {@code action}, when, and which state it leads to.
 * A null target means the action is allowed but leaves the state unchanged.
 */
public record Rule<S extends Situation, A extends Enum<A>, T extends Enum<T>>(
        A action, Role role, Predicate<S> guard, T target) {

    public static <S extends Situation, A extends Enum<A>, T extends Enum<T>> Rule<S, A, T> to(
            A action, Role role, Predicate<S> guard, T target) {
        return new Rule<>(action, role, guard, target);
    }

    public static <S extends Situation, A extends Enum<A>, T extends Enum<T>> Rule<S, A, T> stay(
            A action, Role role, Predicate<S> guard) {
        return new Rule<>(action, role, guard, null);
    }

    public boolean permits(S situation) {
        return situation.actor().role() == role && situation.actorIsParty() && guard.test(situation);
    }

    public Optional<T> targetState() {
        return Optional.ofNullable(target);
    }
}
