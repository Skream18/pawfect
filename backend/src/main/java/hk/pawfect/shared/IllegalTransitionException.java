package hk.pawfect.shared;

public class IllegalTransitionException extends RuntimeException {

    public IllegalTransitionException(Object action, Enum<?> from) {
        super(action + " is not allowed from " + from);
    }

    public IllegalTransitionException(Object action, Enum<?> from, Role role) {
        super(action + " is not allowed for " + role + " from " + from);
    }
}
