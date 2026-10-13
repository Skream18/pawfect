package hk.pawfect.booking;

/** Thrown for a booking that doesn't exist or that the asker isn't part of; both look the same from outside. */
public class BookingNotFoundException extends RuntimeException {

    public BookingNotFoundException(String id) {
        super("No booking " + id);
    }
}
