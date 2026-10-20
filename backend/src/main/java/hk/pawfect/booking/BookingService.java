package hk.pawfect.booking;

import hk.pawfect.payment.PaymentGateway;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.PricingPolicy;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Money;
import hk.pawfect.shared.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Booking and scheduling use cases. Changes run in one transaction each. Reads deliberately don't: the database is
 * a long round trip away, and a read-only transaction costs an extra one just to commit.
 */
@Service
public class BookingService {

    // Same bounds a sitter's profile allows for their nightly rate.
    static final long MIN_RATE_MINOR = 5_000;
    static final long MAX_RATE_MINOR = 200_000;

    private final BookingRepository repository;
    private final SitterCalendar calendar;
    private final PaymentGateway payments;
    private final PricingPolicy pricing;

    public BookingService(BookingRepository repository, SitterCalendar calendar, PaymentGateway payments,
                          PricingPolicy pricing) {
        this.repository = repository;
        this.calendar = calendar;
        this.payments = payments;
        this.pricing = pricing;
    }

    /**
     * Price preview before a request is sent, refusing nights the sitter can't do. The rate comes from the
     * sitter's profile, which still lives in the browser; it moves here when sitter profiles get a backend.
     */
    public BookingQuote quote(String sitterId, LocalDate start, LocalDate end, Money nightlyRate, Instant now) {
        requireStay(start, end, now);
        requireRate(nightlyRate);
        calendar.requireAvailable(sitterId, start, end);
        Money subtotal = nightlyRate.times(ChronoUnit.DAYS.between(start, end));
        Money serviceFee = pricing.serviceFeeOn(subtotal);
        return new BookingQuote(ChronoUnit.DAYS.between(start, end), subtotal, serviceFee, subtotal.plus(serviceFee));
    }

    /** Send Booking Request (report §3.3.2). */
    @Transactional
    public Booking request(Actor owner, String sitterId, String pets, LocalDate start, LocalDate end,
                           Money nightlyRate, Instant now) {
        if (owner.role() != Role.OWNER) throw new IllegalArgumentException("Only pet owners can send booking requests.");
        if (pets == null || pets.isBlank()) throw new IllegalArgumentException("Tell the sitter which pets they'll look after.");
        requireStay(start, end, now);
        requireRate(nightlyRate);
        calendar.requireAvailable(sitterId, start, end);
        Booking booking = Booking.request(UUID.randomUUID().toString(), owner.userId(), sitterId, pets.trim(), start,
                end, nightlyRate, pricing, now);
        return repository.save(booking);
    }

    /** Every action a person takes on a booking. Money moves straight away (see {@link PaymentGateway}). */
    @Transactional
    public Booking act(String id, Actor actor, BookingAction action, PaymentMethod method, Instant now) {
        Booking booking = find(id, actor);
        switch (action) {
            case ACCEPT -> {
                accept(booking, actor, now);
                return booking;
            }
            case DECLINE -> booking.decline(actor, now);
            case CANCEL -> booking.cancel(actor, now);
            case PAY -> {
                if (method == null) throw new IllegalArgumentException("Choose a payment method.");
                booking.pay(actor, method, now);
            }
            case CHECK_IN -> booking.checkIn(actor, now);
            case CHECK_OUT -> booking.checkOut(actor, now);
            case LEAVE_REVIEW -> booking.leaveReview(actor, now);
            case SEND_MESSAGE -> booking.sendMessage(actor, now);
            case SEND_PHOTO_UPDATE -> booking.sendPhotoUpdate(actor, now);
        }
        payments.settle(booking.transactions(), now);
        return repository.save(booking);
    }

    /** Respond to Booking Request (report §3.3.3): accepting declines any overlapping requests to the same sitter. */
    public List<Booking> accept(Booking booking, Actor sitter, Instant now) {
        List<Booking> sitterCalendar = calendarFor(booking);
        booking.accept(sitter, now, sitterCalendar);
        repository.save(booking);

        List<Booking> declined = new ArrayList<>();
        for (Booking other : sitterCalendar) {
            if (!other.id().equals(booking.id()) && other.overlaps(booking) && other.declineBecauseDatesTaken()) {
                repository.save(other);
                declined.add(other);
            }
        }
        return declined;
    }

    /** The scheduled job: settles money still in flight, then applies whichever deadlines have passed. */
    @Transactional
    public List<Booking> applyTimeouts(Instant now) {
        List<Booking> changed = new ArrayList<>();
        for (Booking booking : repository.findActive()) {
            boolean settled = booking.transactions().stream().anyMatch(t -> t.status().inFlight());
            if (settled) payments.settle(booking.transactions(), now);
            boolean timedOut = booking.applyTimeouts(now);
            if (timedOut) payments.settle(booking.transactions(), now);
            if (settled || timedOut) {
                repository.save(booking);
                changed.add(booking);
            }
        }
        return changed;
    }

    public Booking find(String id, Actor actor) {
        return repository.findById(id)
                .filter(b -> visibleTo(b, actor))
                .orElseThrow(() -> new BookingNotFoundException(id));
    }

    public List<Booking> visibleTo(Actor actor) {
        return switch (actor.role()) {
            case OWNER -> repository.findByOwner(actor.userId());
            case SITTER -> repository.findBySitter(actor.userId());
            case ADMIN -> repository.findAll();
        };
    }

    /** Whether {@code actor} is a party to (or admin over) this booking. Compares by id, not object identity. */
    public boolean visibleTo(Booking booking, Actor actor) {
        return switch (actor.role()) {
            case OWNER -> booking.ownerId().equals(actor.userId());
            case SITTER -> booking.sitterId().equals(actor.userId());
            case ADMIN -> true;
        };
    }

    /** The sitter's whole calendar, which accepting checks for clashes and cascades declines through. */
    public List<Booking> calendarFor(Booking booking) {
        return repository.findBySitter(booking.sitterId());
    }

    /** Bookings plus the sitter calendars needed to work out what may be done with them, keyed by sitter id. */
    public record Shown(List<Booking> bookings, Map<String, List<Booking>> calendars) {

        public List<Booking> calendarOf(Booking booking) {
            return calendars.getOrDefault(booking.sitterId(), List.of());
        }
    }

    public Shown list(Actor actor) {
        List<Booking> shown = visibleTo(actor);
        // A sitter's own bookings are already their whole calendar.
        return new Shown(shown, actor.role() == Role.SITTER ? Map.of(actor.userId(), shown) : calendarsFor(shown));
    }

    public Shown show(String id, Actor actor) {
        List<Booking> shown = List.of(find(id, actor));
        return new Shown(shown, calendarsFor(shown));
    }

    /** Only accepting a pending request looks at the sitter's calendar, so other bookings need none. */
    public Map<String, List<Booking>> calendarsFor(List<Booking> shown) {
        Set<String> sitters = shown.stream()
                .filter(b -> b.status() == BookingStatus.PENDING)
                .map(Booking::sitterId)
                .collect(Collectors.toSet());
        if (sitters.isEmpty()) return Map.of();
        return repository.findBySitters(sitters).stream().collect(Collectors.groupingBy(Booking::sitterId));
    }

    private static void requireStay(LocalDate start, LocalDate end, Instant now) {
        if (start == null || end == null) throw new IllegalArgumentException("Choose a start and end date.");
        if (!end.isAfter(start)) throw new IllegalArgumentException("The end date must be after the start date.");
        if (!HongKong.startOf(start).isAfter(now)) {
            throw new IllegalArgumentException("Choose a start date from tomorrow onwards.");
        }
    }

    private static void requireRate(Money nightlyRate) {
        if (nightlyRate == null || nightlyRate.amountMinor() < MIN_RATE_MINOR || nightlyRate.amountMinor() > MAX_RATE_MINOR) {
            throw new IllegalArgumentException("The nightly rate must be between HK$ 50 and HK$ 2,000.");
        }
    }
}
