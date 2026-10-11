package hk.pawfect.statemachine;

import hk.pawfect.shared.IllegalTransitionException;

import java.util.Comparator;
import java.util.List;

/** Both questions, "what may this actor do?" and "may they do this?", are answered from the same rules. */
public final class StateMachine {

    private StateMachine() {
    }

    public static <S extends Situation, A extends Enum<A>, T extends Enum<T>> List<A> allowedActions(
            List<Rule<S, A, T>> rules, S situation) {
        return rules.stream()
                .filter(rule -> rule.permits(situation))
                .map(Rule::action)
                .distinct()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .toList();
    }

    public static <S extends Situation, A extends Enum<A>, T extends Enum<T>> Rule<S, A, T> require(
            List<Rule<S, A, T>> rules, S situation, A action, Enum<?> currentState) {
        return rules.stream()
                .filter(rule -> rule.action() == action && rule.permits(situation))
                .findFirst()
                .orElseThrow(() -> new IllegalTransitionException(action, currentState, situation.actor().role()));
    }
}
