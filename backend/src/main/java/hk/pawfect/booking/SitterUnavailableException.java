package hk.pawfect.booking;

import java.time.LocalDate;

/** Some nights of a requested stay are blocked or already booked. {@code from} and {@code to} are the first and last such night. */
public class SitterUnavailableException extends RuntimeException {

    private final LocalDate from;
    private final LocalDate to;

    public SitterUnavailableException(LocalDate from, LocalDate to) {
        super(from.equals(to)
                ? "This sitter isn't available on " + from + "."
                : "This sitter isn't available from " + from + " to " + to + ".");
        this.from = from;
        this.to = to;
    }

    public LocalDate from() {
        return from;
    }

    public LocalDate to() {
        return to;
    }
}
