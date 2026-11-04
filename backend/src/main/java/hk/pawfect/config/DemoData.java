package hk.pawfect.config;

import hk.pawfect.booking.Booking;
import hk.pawfect.booking.BookingRepository;
import hk.pawfect.booking.BookingService;
import hk.pawfect.payment.PaymentMethod;
import hk.pawfect.payment.PricingPolicy;
import hk.pawfect.payment.Transaction;
import hk.pawfect.profile.PetType;
import hk.pawfect.profile.SitterProfile;
import hk.pawfect.profile.SitterProfileRepository;
import hk.pawfect.shared.Actor;
import hk.pawfect.shared.HongKong;
import hk.pawfect.shared.Money;
import hk.pawfect.verification.BackgroundCheckMethod;
import hk.pawfect.verification.DocumentKind;
import hk.pawfect.verification.VerificationApplication;
import hk.pawfect.verification.VerificationDocument;
import hk.pawfect.verification.VerificationRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Example bookings, sitter profiles and verification applications in every interesting state. */
@Component
@Profile("!test & !live")
public class DemoData implements ApplicationRunner {

    private final BookingRepository bookings;
    private final BookingService bookingService;
    private final VerificationRepository applications;
    private final SitterProfileRepository profiles;
    private final PricingPolicy pricing;
    private final Clock clock;

    public DemoData(BookingRepository bookings, BookingService bookingService, VerificationRepository applications,
                    SitterProfileRepository profiles, PricingPolicy pricing, Clock clock) {
        this.bookings = bookings;
        this.bookingService = bookingService;
        this.applications = applications;
        this.profiles = profiles;
        this.pricing = pricing;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock.withZone(HongKong.ZONE));

        // Bookings, profiles and applications persist across restarts. Re-running this against the same fixed
        // ids would reset live rows, so each table is seeded only while it is empty.
        if (bookings.findAll().isEmpty()) {
            seedBookings(now, today);
        }
        if (profiles.findBySitterId("ivy").isEmpty()) {
            seedProfiles();
        }
        if (applications.findById("va-submitted").isEmpty()) {
            seedApplications(now);
        }
    }

    private void seedBookings(Instant now, LocalDate today) {
        Actor mei = Actor.owner("mei");
        Actor wing = Actor.sitter("wing");
        Money rate = Money.hkd(22_000);

        bookings.save(Booking.request("bk-pending", "mei", "wing", "Bao and Mochi",
                today.plusDays(10), today.plusDays(13), rate, pricing, now.minus(Duration.ofHours(2))));
        bookings.save(Booking.request("bk-pending-overlap", "kit", "wing", "Luna",
                today.plusDays(11), today.plusDays(12), rate, pricing, now.minus(Duration.ofHours(1))));

        Booking unpaid = bookings.save(Booking.request("bk-confirmed-unpaid", "mei", "daniel", "Bao",
                today.plusDays(20), today.plusDays(22), Money.hkd(18_000), pricing, now.minus(Duration.ofHours(5))));
        bookingService.accept(unpaid, Actor.sitter("daniel"), now.minus(Duration.ofHours(3)));

        Booking paid = bookings.save(Booking.request("bk-confirmed-paid", "ada", "wing", "Pepper",
                today.plusDays(30), today.plusDays(33), rate, pricing, now.minus(Duration.ofDays(1))));
        bookingService.accept(paid, wing, now.minus(Duration.ofHours(20)));
        settle(paid.pay(Actor.owner("ada"), PaymentMethod.WECHAT_PAY, now.minus(Duration.ofHours(19))), now);
        bookings.save(paid);

        Instant pastStart = HongKong.startOf(today.minusDays(1));
        Booking stay = bookings.save(Booking.request("bk-in-progress", "mei", "wing", "Mochi",
                today.minusDays(1), today.plusDays(2), rate, pricing, pastStart.minus(Duration.ofDays(5))));
        bookingService.accept(stay, wing, pastStart.minus(Duration.ofDays(5)).plus(Duration.ofHours(2)));
        settle(stay.pay(mei, PaymentMethod.CARD, pastStart.minus(Duration.ofDays(4))), pastStart);
        stay.checkIn(wing, pastStart.plus(Duration.ofHours(9)));
        bookings.save(stay);

        Instant oldStart = HongKong.startOf(today.minusDays(20));
        Booking done = bookings.save(Booking.request("bk-completed", "mei", "daniel", "Bao",
                today.minusDays(20), today.minusDays(17), Money.hkd(18_000), pricing, oldStart.minus(Duration.ofDays(6))));
        Actor daniel = Actor.sitter("daniel");
        bookingService.accept(done, daniel, oldStart.minus(Duration.ofDays(6)).plus(Duration.ofHours(2)));
        settle(done.pay(mei, PaymentMethod.CARD, oldStart.minus(Duration.ofDays(5))), oldStart);
        done.checkIn(daniel, oldStart.plus(Duration.ofHours(8)));
        done.checkOut(daniel, HongKong.startOf(today.minusDays(17)).plus(Duration.ofHours(10)));
        bookings.save(done);

        Booking expired = bookings.save(Booking.request("bk-expired", "kit", "daniel", "Luna",
                today.plusDays(5), today.plusDays(7), Money.hkd(18_000), pricing, now.minus(Duration.ofDays(2))));
        expired.applyTimeouts(now);
        bookings.save(expired);
    }

    private void seedProfiles() {
        saveProfile("ivy");
        saveProfile("joe");
        saveProfile("wing");
    }

    private void saveProfile(String sitterId) {
        profiles.save(SitterProfile.of(sitterId, "tai-hang",
                "I look after dogs and cats in Tai Hang, including overnight stays and midday walks.",
                List.of("Overnight stays"), List.of(PetType.DOG, PetType.CAT), Money.hkd(22_000), 5));
    }

    private void seedApplications(Instant now) {
        applications.save(VerificationApplication.submit("va-submitted", "ivy",
                documents("hkid-ivy.pdf", "address-ivy.pdf"), now.minus(Duration.ofHours(6))));

        VerificationApplication reviewing = VerificationApplication.submit("va-under-review", "joe",
                documents("hkid-joe.pdf", "address-joe.pdf"), now.minus(Duration.ofDays(2)));
        Actor sam = Actor.admin("sam");
        reviewing.startReview(sam, now.minus(Duration.ofDays(1)));
        reviewing.startBackgroundCheck(sam, BackgroundCheckMethod.MANUAL, now.minus(Duration.ofHours(20)));
        reviewing.recordBackgroundCheckResult(sam, true, now.minus(Duration.ofHours(4)));
        applications.save(reviewing);

        VerificationApplication approved = VerificationApplication.submit("va-approved", "wing",
                documents("hkid-wing.pdf", "address-wing.pdf"), now.minus(Duration.ofDays(40)));
        approved.startReview(sam, now.minus(Duration.ofDays(39)));
        approved.startBackgroundCheck(sam, BackgroundCheckMethod.MANUAL, now.minus(Duration.ofDays(39)));
        approved.recordBackgroundCheckResult(sam, true, now.minus(Duration.ofDays(38)));
        approved.approve(sam, now.minus(Duration.ofDays(38)));
        applications.save(approved);
    }

    private static List<VerificationDocument> documents(String idFile, String addressFile) {
        return List.of(
                VerificationDocument.of(DocumentKind.GOVERNMENT_ID, idFile, "application/pdf", new byte[] {'%', 'P', 'D', 'F'}),
                VerificationDocument.of(DocumentKind.PROOF_OF_ADDRESS, addressFile, "application/pdf", new byte[] {'%', 'P', 'D', 'F'}));
    }

    private static void settle(Transaction charge, Instant now) {
        charge.startProcessing(now);
        charge.succeed(now);
    }
}
