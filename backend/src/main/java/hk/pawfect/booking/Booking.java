package hk.pawfect.booking;

import hk.pawfect.booking.state.BookingStates;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.PricingPolicy;
import hk.pawfect.payment.Transaction;
import hk.pawfect.payment.TransactionKind;
import hk.pawfect.payment.TransactionStatus;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Money;
import hk.pawfect.statemachine.Rule;
import hk.pawfect.statemachine.StateMachine;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** State Pattern context (report §4.3.5 A). Every action goes through the current state's rules. */
public final class Booking {

    static final Duration REPLY_WINDOW = Duration.ofHours(24);
    static final Duration PAYMENT_WINDOW = Duration.ofHours(24);

    private final String id;
    private final String ownerId;
    private final String sitterId;
    private final String pets;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final Money nightlyRate;
    private final Money subtotal;
    private final Money serviceFee;
    private final Instant sentAt;
    private final Instant replyDeadline;
    private final List<Transaction> transactions = new ArrayList<>();

    private final BookingContext context = new Context();
    private BookingState state = BookingStates.of(BookingStatus.PENDING);
    private Instant confirmedAt;
    private Instant paymentDeadline;
    private DeclineReason declineReason;
    private CancellationReason cancellationReason;
    private Instant checkedInAt;
    private Instant completedAt;
    private boolean completedAutomatically;
    private boolean reviewLeft;

    private Booking(String id, String ownerId, String sitterId, String pets, LocalDate startDate, LocalDate endDate,
                    Money nightlyRate, PricingPolicy pricing, Instant sentAt) {
        this.id = Objects.requireNonNull(id);
        this.ownerId = Objects.requireNonNull(ownerId);
        this.sitterId = Objects.requireNonNull(sitterId);
        this.pets = Objects.requireNonNull(pets);
        this.startDate = Objects.requireNonNull(startDate);
        this.endDate = Objects.requireNonNull(endDate);
        this.nightlyRate = Objects.requireNonNull(nightlyRate);
        this.sentAt = Objects.requireNonNull(sentAt);
        if (!endDate.isAfter(startDate)) throw new IllegalArgumentException("A stay must be at least one night");
        if (!HongKong.startOf(startDate).isAfter(sentAt)) {
            throw new IllegalArgumentException("A booking can only be requested for a stay that hasn't started");
        }
        this.subtotal = nightlyRate.times(nights());
        this.serviceFee = pricing.serviceFeeOn(subtotal);
        this.replyDeadline = earlier(sentAt.plus(REPLY_WINDOW), stayStart());
    }

    /** For {@link #reconstitute}: stored values go straight onto the fields, no recomputation or validation. */
    private Booking(String id, String ownerId, String sitterId, String pets, LocalDate startDate, LocalDate endDate,
                    Money nightlyRate, Money subtotal, Money serviceFee, Instant sentAt, Instant replyDeadline) {
        this.id = Objects.requireNonNull(id);
        this.ownerId = Objects.requireNonNull(ownerId);
        this.sitterId = Objects.requireNonNull(sitterId);
        this.pets = Objects.requireNonNull(pets);
        this.startDate = Objects.requireNonNull(startDate);
        this.endDate = Objects.requireNonNull(endDate);
        this.nightlyRate = Objects.requireNonNull(nightlyRate);
        this.subtotal = Objects.requireNonNull(subtotal);
        this.serviceFee = Objects.requireNonNull(serviceFee);
        this.sentAt = Objects.requireNonNull(sentAt);
        this.replyDeadline = Objects.requireNonNull(replyDeadline);
    }

    /** Send Booking Request (report §3.3.2): the owner asks the sitter; the booking starts as Pending. */
    public static Booking request(String id, String ownerId, String sitterId, String pets, LocalDate startDate,
                                  LocalDate endDate, Money nightlyRate, PricingPolicy pricing, Instant now) {
        return new Booking(id, ownerId, sitterId, pets, startDate, endDate, nightlyRate, pricing, now);
    }

    /** Rebuilds a booking exactly as stored, bypassing guarded transitions. For persistence mappers only. */
    @SuppressWarnings("java:S107")
    public static Booking reconstitute(String id, String ownerId, String sitterId, String pets, LocalDate startDate,
            LocalDate endDate, Money nightlyRate, Money subtotal, Money serviceFee, Instant sentAt,
            Instant replyDeadline, BookingStatus status, Instant confirmedAt, Instant paymentDeadline,
            DeclineReason declineReason, CancellationReason cancellationReason, Instant checkedInAt,
            Instant completedAt, boolean completedAutomatically, boolean reviewLeft, List<Transaction> transactions) {
        Booking booking = new Booking(id, ownerId, sitterId, pets, startDate, endDate, nightlyRate, subtotal,
                serviceFee, sentAt, replyDeadline);
        booking.state = BookingStates.of(status);
        booking.confirmedAt = confirmedAt;
        booking.paymentDeadline = paymentDeadline;
        booking.declineReason = declineReason;
        booking.cancellationReason = cancellationReason;
        booking.checkedInAt = checkedInAt;
        booking.completedAt = completedAt;
        booking.completedAutomatically = completedAutomatically;
        booking.reviewLeft = reviewLeft;
        booking.transactions.addAll(transactions);
        return booking;
    }

    // --- What may happen next ------------------------------------------------------------------------------

    public List<BookingAction> allowedActions(Actor actor, Instant now, List<Booking> sitterCalendar) {
        return StateMachine.allowedActions(state.rules(), situation(actor, now, sitterCalendar));
    }

    // --- Actions taken by people ----------------------------------------------------------------------------

    public void accept(Actor actor, Instant now, List<Booking> sitterCalendar) {
        transition(BookingAction.ACCEPT, actor, now, sitterCalendar);
    }

    public void decline(Actor actor, Instant now) {
        transition(BookingAction.DECLINE, actor, now, List.of());
        declineReason = DeclineReason.SITTER_DECLINED;
    }

    public void cancel(Actor actor, Instant now) {
        BookingState from = state;
        transition(BookingAction.CANCEL, actor, now, List.of());
        from.onCancelled(context, actor);
    }

    /** Pay for booking: starts a new booking charge for the full amount. */
    public Transaction pay(Actor actor, PaymentMethod method, Instant now) {
        transition(BookingAction.PAY, actor, now, List.of());
        Transaction charge = Transaction.charge(method, total(), now);
        transactions.add(charge);
        return charge;
    }

    public void checkIn(Actor actor, Instant now) {
        transition(BookingAction.CHECK_IN, actor, now, List.of());
    }

    public void checkOut(Actor actor, Instant now) {
        transition(BookingAction.CHECK_OUT, actor, now, List.of());
    }

    public void sendMessage(Actor actor, Instant now) {
        transition(BookingAction.SEND_MESSAGE, actor, now, List.of());
    }

    public void sendPhotoUpdate(Actor actor, Instant now) {
        transition(BookingAction.SEND_PHOTO_UPDATE, actor, now, List.of());
    }

    public void leaveReview(Actor actor, Instant now) {
        transition(BookingAction.LEAVE_REVIEW, actor, now, List.of());
        reviewLeft = true;
    }

    // --- Moves the system makes on its own -----------------------------------------------------------------

    /** Applies whichever deadline the current state has, if it has passed. Returns true if the booking changed. */
    public boolean applyTimeouts(Instant now) {
        return state.applyTimeout(context, now);
    }

    /** The sitter accepted another booking for overlapping dates. */
    public boolean declineBecauseDatesTaken() {
        return state.declineBecauseDatesTaken(context);
    }

    // --- Derived facts -----------------------------------------------------------------------------------

    public PaymentSummary paymentSummary() {
        Optional<Transaction> refund = latest(TransactionKind.REFUND);
        if (refund.isPresent()) {
            return switch (refund.get().status()) {
                case SUCCEEDED -> PaymentSummary.REFUNDED;
                case FAILED -> PaymentSummary.REFUND_FAILED;
                case PENDING, PROCESSING -> PaymentSummary.REFUND_PROCESSING;
            };
        }
        if (hasSucceededCharge()) return PaymentSummary.PAID;
        if (status() != BookingStatus.CONFIRMED) return PaymentSummary.NOT_DUE;
        return latest(TransactionKind.BOOKING_CHARGE)
                .map(charge -> charge.status() == TransactionStatus.FAILED
                        ? PaymentSummary.PAYMENT_FAILED
                        : PaymentSummary.PROCESSING)
                .orElse(PaymentSummary.UNPAID);
    }

    public boolean overlaps(Booking other) {
        return startDate.isBefore(other.endDate) && other.startDate.isBefore(endDate);
    }

    public boolean hasSucceededCharge() {
        return charges().anyMatch(t -> t.status() == TransactionStatus.SUCCEEDED);
    }

    public boolean hasChargeInFlight() {
        return charges().anyMatch(t -> t.status().inFlight());
    }

    public long nights() {
        return ChronoUnit.DAYS.between(startDate, endDate);
    }

    public Instant stayStart() {
        return HongKong.startOf(startDate);
    }

    /** The end of the last day of the stay. */
    public Instant stayEnd() {
        return HongKong.startOf(endDate.plusDays(1));
    }

    public Money total() {
        return subtotal.plus(serviceFee);
    }

    // --- Internals ---------------------------------------------------------------------------------------

    private void transition(BookingAction action, Actor actor, Instant now, List<Booking> sitterCalendar) {
        Rule<BookingSituation, BookingAction, BookingStatus> rule =
                StateMachine.require(state.rules(), situation(actor, now, sitterCalendar), action, status());
        rule.targetState().ifPresent(next -> enter(next, now, false));
    }

    private BookingSituation situation(Actor actor, Instant now, List<Booking> sitterCalendar) {
        return new BookingSituation(this, actor, now, sitterCalendar);
    }

    private void enter(BookingStatus next, Instant now, boolean bySystem) {
        state = BookingStates.of(next);
        state.onEntered(context, now, bySystem);
    }

    /** What states are allowed to do to this booking; see {@link BookingContext}. */
    private final class Context implements BookingContext {

        @Override
        public Instant replyDeadline() {
            return replyDeadline;
        }

        @Override
        public Instant paymentDeadline() {
            return paymentDeadline;
        }

        @Override
        public Instant stayEnd() {
            return Booking.this.stayEnd();
        }

        @Override
        public boolean hasSucceededCharge() {
            return Booking.this.hasSucceededCharge();
        }

        @Override
        public boolean hasChargeInFlight() {
            return Booking.this.hasChargeInFlight();
        }

        @Override
        public void moveTo(BookingStatus next) {
            state = BookingStates.of(next);
        }

        @Override
        public void enter(BookingStatus next, Instant now, boolean bySystem) {
            Booking.this.enter(next, now, bySystem);
        }

        @Override
        public void recordDeclineReason(DeclineReason reason) {
            declineReason = reason;
        }

        @Override
        public void recordCancellationReason(CancellationReason reason) {
            cancellationReason = reason;
        }

        @Override
        public void openPaymentWindow(Instant now) {
            confirmedAt = now;
            paymentDeadline = earlier(now.plus(PAYMENT_WINDOW), stayStart());
        }

        @Override
        public void recordCheckIn(Instant now) {
            checkedInAt = now;
        }

        @Override
        public void disbursePayout(Instant now, boolean automatically) {
            completedAt = now;
            completedAutomatically = automatically;
            transactions.add(Transaction.payout(subtotal, now));
        }

        @Override
        public void refundIfPaid(Instant now) {
            charges().filter(t -> t.status() == TransactionStatus.SUCCEEDED)
                    .findFirst()
                    .ifPresent(charge -> transactions.add(Transaction.refundOf(charge, now)));
        }
    }

    private java.util.stream.Stream<Transaction> charges() {
        return transactions.stream().filter(t -> t.kind() == TransactionKind.BOOKING_CHARGE);
    }

    private Optional<Transaction> latest(TransactionKind kind) {
        return transactions.stream()
                .filter(t -> t.kind() == kind)
                .max(Comparator.comparing(Transaction::createdAt));
    }

    private static Instant earlier(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    // --- Accessors -----------------------------------------------------------------------------------------

    public String id() {
        return id;
    }

    public String ownerId() {
        return ownerId;
    }

    public String sitterId() {
        return sitterId;
    }

    public String pets() {
        return pets;
    }

    public LocalDate startDate() {
        return startDate;
    }

    public LocalDate endDate() {
        return endDate;
    }

    public Money nightlyRate() {
        return nightlyRate;
    }

    public Money subtotal() {
        return subtotal;
    }

    public Money serviceFee() {
        return serviceFee;
    }

    public BookingStatus status() {
        return state.status();
    }

    public Instant sentAt() {
        return sentAt;
    }

    public Instant replyDeadline() {
        return replyDeadline;
    }

    public Instant confirmedAt() {
        return confirmedAt;
    }

    public Instant paymentDeadline() {
        return paymentDeadline;
    }

    public DeclineReason declineReason() {
        return declineReason;
    }

    public CancellationReason cancellationReason() {
        return cancellationReason;
    }

    public Instant checkedInAt() {
        return checkedInAt;
    }

    public Instant completedAt() {
        return completedAt;
    }

    public boolean completedAutomatically() {
        return completedAutomatically;
    }

    public boolean reviewLeft() {
        return reviewLeft;
    }

    public List<Transaction> transactions() {
        return Collections.unmodifiableList(transactions);
    }
}
