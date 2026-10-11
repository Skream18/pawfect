package hk.pawfect.booking;

import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.IllegalTransitionException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static hk.pawfect.booking.BookingFixtures.EVERYONE;
import static hk.pawfect.booking.BookingFixtures.STAY_END;
import static hk.pawfect.booking.BookingFixtures.STAY_START;
import static hk.pawfect.booking.BookingFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * For every situation, person and action: the action is listed in allowedActions exactly when performing it
 * succeeds. This is what lets the frontend trust allowedActions instead of keeping its own rules.
 */
class BookingAllowedActionsTest {

    record Scenario(String name, Supplier<Booking> booking, Instant now) {
        @Override
        public String toString() {
            return name;
        }
    }

    static final List<Scenario> SCENARIOS = List.of(
            new Scenario("pending", BookingFixtures::pending, at(Duration.ofHours(1))),
            new Scenario("pending past reply deadline", BookingFixtures::pending, at(Duration.ofHours(25))),
            new Scenario("confirmed unpaid", BookingFixtures::confirmed, at(Duration.ofHours(2))),
            new Scenario("confirmed past payment deadline", BookingFixtures::confirmed, at(Duration.ofHours(26))),
            new Scenario("confirmed with charge in flight", BookingFixtures::chargeInFlight, at(Duration.ofHours(3))),
            new Scenario("confirmed after failed charge", BookingFixtures::chargeFailed, at(Duration.ofHours(3))),
            new Scenario("confirmed paid, before stay", BookingFixtures::paid, at(Duration.ofHours(3))),
            new Scenario("confirmed paid, stay started", BookingFixtures::paid, STAY_START.plus(Duration.ofHours(1))),
            new Scenario("in progress", BookingFixtures::inProgress, STAY_START.plus(Duration.ofDays(1))),
            new Scenario("completed", BookingFixtures::completed, STAY_END.plus(Duration.ofHours(1))),
            new Scenario("completed and reviewed", BookingFixtures::reviewed, STAY_END.plus(Duration.ofDays(2))),
            new Scenario("declined", BookingFixtures::declined, at(Duration.ofHours(2))),
            new Scenario("expired", BookingFixtures::expired, at(Duration.ofHours(30))),
            new Scenario("cancelled", BookingFixtures::cancelled, at(Duration.ofHours(2))));

    static Stream<Arguments> everyCombination() {
        return SCENARIOS.stream().flatMap(scenario -> EVERYONE.stream().flatMap(actor ->
                Arrays.stream(BookingAction.values()).map(action -> Arguments.of(scenario, actor, action))));
    }

    @ParameterizedTest(name = "{0} / {1} / {2}")
    @MethodSource("everyCombination")
    void allowedActionsMatchWhatActuallySucceeds(Scenario scenario, Actor actor, BookingAction action) {
        boolean listed = scenario.booking().get().allowedActions(actor, scenario.now(), List.of()).contains(action);
        boolean succeeds = succeeds(scenario.booking().get(), actor, action, scenario.now());

        assertThat(listed).as("listed in allowedActions").isEqualTo(succeeds);
    }

    private static boolean succeeds(Booking booking, Actor actor, BookingAction action, Instant now) {
        try {
            switch (action) {
                case ACCEPT -> booking.accept(actor, now, List.of());
                case DECLINE -> booking.decline(actor, now);
                case PAY -> booking.pay(actor, PaymentMethod.CARD, now);
                case CHECK_IN -> booking.checkIn(actor, now);
                case CHECK_OUT -> booking.checkOut(actor, now);
                case CANCEL -> booking.cancel(actor, now);
                case SEND_MESSAGE -> booking.sendMessage(actor, now);
                case SEND_PHOTO_UPDATE -> booking.sendPhotoUpdate(actor, now);
                case LEAVE_REVIEW -> booking.leaveReview(actor, now);
            }
            return true;
        } catch (IllegalTransitionException e) {
            return false;
        }
    }
}
