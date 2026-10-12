package hk.pawfect.booking;

import hk.pawfect.statemachine.Rule;

import java.util.List;

/** State Pattern (report §4.3.5 A): each status is a class that declares the moves allowed from it. */
public interface BookingState {

    BookingStatus status();

    List<Rule<BookingSituation, BookingAction, BookingStatus>> rules();
}
