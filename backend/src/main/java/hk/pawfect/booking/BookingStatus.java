package hk.pawfect.booking;

public enum BookingStatus {
    PENDING,
    CONFIRMED,
    IN_PROGRESS,
    COMPLETED,
    DECLINED,
    EXPIRED,
    CANCELLED;

    public boolean isTerminal() {
        return this == COMPLETED || this == DECLINED || this == EXPIRED || this == CANCELLED;
    }

    /** Whether a booking in this status holds its dates on the sitter's calendar. */
    public boolean holdsDates() {
        return this == CONFIRMED || this == IN_PROGRESS;
    }
}
