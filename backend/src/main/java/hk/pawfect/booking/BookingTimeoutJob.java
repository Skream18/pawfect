package hk.pawfect.booking;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;

/** Expires unanswered requests, cancels unpaid bookings and completes stays nobody checked out of. */
@Component
public class BookingTimeoutJob {

    private final BookingService bookings;
    private final Clock clock;

    public BookingTimeoutJob(BookingService bookings, Clock clock) {
        this.bookings = bookings;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT1M")
    public void run() {
        bookings.applyTimeouts(clock.instant());
    }
}
