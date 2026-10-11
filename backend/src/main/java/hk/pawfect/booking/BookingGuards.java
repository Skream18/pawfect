package hk.pawfect.booking;

import java.util.function.Predicate;

public final class BookingGuards {

    private BookingGuards() {
    }

    public static final Predicate<BookingSituation> ALWAYS = s -> true;

    public static final Predicate<BookingSituation> BEFORE_REPLY_DEADLINE =
            s -> s.now().isBefore(s.booking().replyDeadline());

    public static final Predicate<BookingSituation> NO_CALENDAR_CLASH = s -> s.sitterCalendar().stream()
            .filter(other -> !other.id().equals(s.booking().id()))
            .filter(other -> other.status().holdsDates())
            .noneMatch(other -> other.overlaps(s.booking()));

    public static final Predicate<BookingSituation> BEFORE_PAYMENT_DEADLINE =
            s -> s.now().isBefore(s.booking().paymentDeadline());

    public static final Predicate<BookingSituation> NO_OPEN_OR_SUCCEEDED_CHARGE =
            s -> !s.booking().hasSucceededCharge() && !s.booking().hasChargeInFlight();

    public static final Predicate<BookingSituation> NO_CHARGE_IN_FLIGHT = s -> !s.booking().hasChargeInFlight();

    public static final Predicate<BookingSituation> PAID = s -> s.booking().hasSucceededCharge();

    public static final Predicate<BookingSituation> STAY_HAS_STARTED =
            s -> !s.now().isBefore(s.booking().stayStart());

    public static final Predicate<BookingSituation> NO_REVIEW_YET = s -> !s.booking().reviewLeft();
}
