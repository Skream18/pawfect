package hk.pawfect.booking;

import hk.pawfect.payment.FailureReason;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.PricingPolicy;
import hk.pawfect.payment.Transaction;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Money;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

/** A fixed timeline: Mei asks Wing on 1 November 2026 to look after Bao and Mochi from 14 to 17 November. */
final class BookingFixtures {

    static final Instant T0 = ZonedDateTime.of(2026, 11, 1, 10, 0, 0, 0, HongKong.ZONE).toInstant();
    static final LocalDate START = LocalDate.of(2026, 11, 14);
    static final LocalDate END = LocalDate.of(2026, 11, 17);
    static final Instant STAY_START = HongKong.startOf(START);
    static final Instant STAY_END = HongKong.startOf(END.plusDays(1));
    static final PricingPolicy PRICING = new PricingPolicy(new BigDecimal("0.12"));
    static final Money RATE = Money.hkd(22_000);

    static final Actor OWNER = Actor.owner("mei");
    static final Actor SITTER = Actor.sitter("wing");
    static final Actor OTHER_OWNER = Actor.owner("kit");
    static final Actor OTHER_SITTER = Actor.sitter("daniel");
    static final Actor ADMIN = Actor.admin("sam");
    static final List<Actor> EVERYONE = List.of(OWNER, SITTER, OTHER_OWNER, OTHER_SITTER, ADMIN);

    private BookingFixtures() {
    }

    static Instant at(Duration afterT0) {
        return T0.plus(afterT0);
    }

    static Booking pending() {
        return Booking.request("bk-1", "mei", "wing", "Bao and Mochi", START, END, RATE, PRICING, T0);
    }

    static Booking confirmed() {
        Booking b = pending();
        b.accept(SITTER, at(Duration.ofHours(1)), List.of());
        return b;
    }

    static Booking chargeInFlight() {
        Booking b = confirmed();
        b.pay(OWNER, PaymentMethod.CARD, at(Duration.ofHours(2))).startProcessing(at(Duration.ofHours(2)));
        return b;
    }

    static Booking chargeFailed() {
        Booking b = confirmed();
        Transaction charge = b.pay(OWNER, PaymentMethod.CARD, at(Duration.ofHours(2)));
        charge.startProcessing(at(Duration.ofHours(2)));
        charge.fail(FailureReason.INSUFFICIENT_FUNDS, at(Duration.ofHours(2)));
        return b;
    }

    static Booking paid() {
        Booking b = confirmed();
        Transaction charge = b.pay(OWNER, PaymentMethod.WECHAT_PAY, at(Duration.ofHours(2)));
        charge.startProcessing(at(Duration.ofHours(2)));
        charge.succeed(at(Duration.ofHours(2)));
        return b;
    }

    static Booking inProgress() {
        Booking b = paid();
        b.checkIn(SITTER, STAY_START.plus(Duration.ofHours(9)));
        return b;
    }

    static Booking completed() {
        Booking b = inProgress();
        b.checkOut(SITTER, STAY_END.minus(Duration.ofHours(6)));
        return b;
    }

    static Booking reviewed() {
        Booking b = completed();
        b.leaveReview(OWNER, STAY_END.plus(Duration.ofDays(1)));
        return b;
    }

    static Booking declined() {
        Booking b = pending();
        b.decline(SITTER, at(Duration.ofHours(1)));
        return b;
    }

    static Booking expired() {
        Booking b = pending();
        b.applyTimeouts(at(Duration.ofHours(24)));
        return b;
    }

    static Booking cancelled() {
        Booking b = pending();
        b.cancel(OWNER, at(Duration.ofHours(1)));
        return b;
    }
}
