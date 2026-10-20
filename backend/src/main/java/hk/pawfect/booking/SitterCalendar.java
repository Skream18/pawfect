package hk.pawfect.booking;

import hk.pawfect.shared.Actor;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;

/** The sitter's availability (§2.4.3): nights they've blocked, plus nights held by confirmed or in-progress bookings. */
@Service
public class SitterCalendar {

    private final BookingRepository bookings;
    private final UnavailableDateRepository unavailable;

    public SitterCalendar(BookingRepository bookings, UnavailableDateRepository unavailable) {
        this.bookings = bookings;
        this.unavailable = unavailable;
    }

    public List<LocalDate> unavailableDates(Actor sitter) {
        requireSitter(sitter);
        return unavailable.findBySitter(sitter.userId());
    }

    @Transactional
    public List<LocalDate> setUnavailable(Actor sitter, LocalDate date, boolean blocked, Instant now) {
        requireSitter(sitter);
        if (!date.isAfter(LocalDate.ofInstant(now, HongKong.ZONE))) {
            throw new IllegalArgumentException("Past days can't be changed.");
        }
        if (blocked) {
            if (bookedNights(sitter.userId(), date, date.plusDays(1)).contains(date)) {
                throw new IllegalStateException("That day is booked. Cancel the booking first if you can't do it.");
            }
            unavailable.add(sitter.userId(), date);
        } else {
            unavailable.remove(sitter.userId(), date);
        }
        return unavailable.findBySitter(sitter.userId());
    }

    /** Throws {@link SitterUnavailableException} if any night from {@code start} up to {@code end} is blocked or booked. */
    public void requireAvailable(String sitterId, LocalDate start, LocalDate end) {
        // Two independent reads: run them side by side, since each one is a full round trip to the database.
        CompletableFuture<List<LocalDate>> blocked =
                CompletableFuture.supplyAsync(() -> unavailable.findBySitterBetween(sitterId, start, end));
        TreeSet<LocalDate> taken = new TreeSet<>(bookedNights(sitterId, start, end));
        taken.addAll(blocked.join());
        if (!taken.isEmpty()) throw new SitterUnavailableException(taken.first(), taken.last());
    }

    private Set<LocalDate> bookedNights(String sitterId, LocalDate start, LocalDate end) {
        Set<LocalDate> nights = new HashSet<>();
        for (Booking b : bookings.findBySitter(sitterId)) {
            if (!b.status().holdsDates()) continue;
            LocalDate from = b.startDate().isAfter(start) ? b.startDate() : start;
            LocalDate until = b.endDate().isBefore(end) ? b.endDate() : end;
            for (LocalDate night = from; night.isBefore(until); night = night.plusDays(1)) nights.add(night);
        }
        return nights;
    }

    private static void requireSitter(Actor actor) {
        if (actor.role() != Role.SITTER) throw new IllegalArgumentException("Only sitters have a calendar.");
    }
}
