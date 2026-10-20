package hk.pawfect.booking;

import java.time.LocalDate;
import java.util.List;

/** Days a sitter has blocked on their calendar. A date means that night: a stay from the 1st to the 3rd covers the 1st and 2nd. */
public interface UnavailableDateRepository {

    List<LocalDate> findBySitter(String sitterId);

    /** Blocked nights from {@code from} up to, not including, {@code until}. */
    List<LocalDate> findBySitterBetween(String sitterId, LocalDate from, LocalDate until);

    void add(String sitterId, LocalDate date);

    void remove(String sitterId, LocalDate date);
}
