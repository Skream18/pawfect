package hk.pawfect.booking.state;

import hk.pawfect.booking.BookingState;
import hk.pawfect.booking.BookingStatus;

public final class BookingStates {

    private static final BookingState PENDING = new PendingState();
    private static final BookingState CONFIRMED = new ConfirmedState();
    private static final BookingState IN_PROGRESS = new InProgressState();
    private static final BookingState COMPLETED = new CompletedState();
    private static final BookingState DECLINED = new EndedState(BookingStatus.DECLINED);
    private static final BookingState EXPIRED = new EndedState(BookingStatus.EXPIRED);
    private static final BookingState CANCELLED = new EndedState(BookingStatus.CANCELLED);

    private BookingStates() {
    }

    public static BookingState of(BookingStatus status) {
        return switch (status) {
            case PENDING -> PENDING;
            case CONFIRMED -> CONFIRMED;
            case IN_PROGRESS -> IN_PROGRESS;
            case COMPLETED -> COMPLETED;
            case DECLINED -> DECLINED;
            case EXPIRED -> EXPIRED;
            case CANCELLED -> CANCELLED;
        };
    }
}
