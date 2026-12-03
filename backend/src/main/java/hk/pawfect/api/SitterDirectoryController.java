package hk.pawfect.api;

import hk.pawfect.booking.SitterCalendar;
import hk.pawfect.booking.SitterUnavailableException;
import hk.pawfect.profile.PetType;
import hk.pawfect.profile.SitterProfile;
import hk.pawfect.profile.SitterProfileRepository;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.shared.Money;
import hk.pawfect.verification.VerificationRepository;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The sitters an owner can find: approved by an admin, with a saved profile, and not suspended. */
@RestController
@RequestMapping("/api/sitters")
public class SitterDirectoryController {

    public record SitterListing(String id, String name, String districtId, String bio, List<String> skills,
                                List<PetType> petTypes, Money nightlyRate, int radiusKm) {
    }

    private final VerificationRepository applications;
    private final SitterProfileRepository profiles;
    private final AccountDirectory directory;
    private final AccountStatus status;
    private final SitterCalendar calendar;

    public SitterDirectoryController(VerificationRepository applications, SitterProfileRepository profiles,
                                     AccountDirectory directory, AccountStatus status, SitterCalendar calendar) {
        this.applications = applications;
        this.profiles = profiles;
        this.directory = directory;
        this.status = status;
        this.calendar = calendar;
    }

    @GetMapping
    @Operation(operationId = "listApprovedSitters", summary = "Approved sitters with a profile; optionally only those free for the dates")
    public List<SitterListing> list(@RequestParam(required = false) LocalDate startDate,
                                    @RequestParam(required = false) LocalDate endDate) {
        Set<String> ids = new HashSet<>(applications.findApprovedSitterIds());
        if (ids.isEmpty()) return List.of();
        Map<String, AccountDirectory.Entry> people = new java.util.HashMap<>();
        directory.all().forEach(entry -> people.put(entry.id(), entry));
        return ids.stream().sorted()
                .map(id -> profiles.findBySitterId(id).map(profile -> listing(profile, people.get(id))).orElse(null))
                .filter(java.util.Objects::nonNull)
                .filter(listing -> !status.suspended(listing.id()))
                .filter(listing -> startDate == null || endDate == null || free(listing.id(), startDate, endDate))
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getApprovedSitter")
    public ResponseEntity<SitterListing> get(@PathVariable String id) {
        if (!applications.findApprovedSitterIds().contains(id) || status.suspended(id)) return ResponseEntity.notFound().build();
        return profiles.findBySitterId(id)
                .map(profile -> ResponseEntity.ok(listing(profile, directory.all().stream()
                        .filter(entry -> entry.id().equals(id)).findFirst().orElse(null))))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private boolean free(String sitterId, LocalDate start, LocalDate end) {
        try {
            calendar.requireAvailable(sitterId, start, end);
            return true;
        } catch (SitterUnavailableException e) {
            return false;
        }
    }

    private static SitterListing listing(SitterProfile profile, AccountDirectory.Entry person) {
        return new SitterListing(profile.sitterId(), person == null ? profile.sitterId() : person.name(),
                profile.districtId(), profile.bio(), profile.skills(), profile.petTypes(), profile.nightlyRate(),
                profile.radiusKm());
    }
}
