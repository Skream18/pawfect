package hk.pawfect.booking;

import java.time.Instant;

/**
 * What a {@link BookingState} may see and do to the booking it belongs to (State pattern, report §4.3.5 A).
 * Deliberately narrow: states act through this instead of reaching into {@link Booking}'s fields.
 */
public interface BookingContext {

    Instant replyDeadline();

    Instant paymentDeadline();

    Instant stayEnd();

    boolean hasSucceededCharge();

    boolean hasChargeInFlight();

    /** Switches state without running the new state's entry action. */
    void moveTo(BookingStatus next);

    /** Switches state and runs the new state's entry action. {@code bySystem} is true for deadline-driven moves. */
    void enter(BookingStatus next, Instant now, boolean bySystem);

    void recordDeclineReason(DeclineReason reason);

    void recordCancellationReason(CancellationReason reason);

    /** Starts the owner's payment window once the sitter has accepted. */
    void openPaymentWindow(Instant now);

    void recordCheckIn(Instant now);

    /** Records completion and creates the sitter's payout. */
    void disbursePayout(Instant now, boolean automatically);

    /** Returns the owner's money if a charge has succeeded. */
    void refundIfPaid(Instant now);
}
