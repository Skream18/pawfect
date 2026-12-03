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
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Owners find only sitters an admin approved, who have a profile, are not suspended, and are free on the dates. */
class SitterDirectoryControllerTest {

    static final String BIO = "I look after birds and parrots in Kowloon Tong, including overnight stays and walks.";
    final VerificationRepository applications = mock(VerificationRepository.class);
    final SitterProfileRepository profiles = mock(SitterProfileRepository.class);
    final AccountDirectory directory = mock(AccountDirectory.class);
    final AccountStatus status = mock(AccountStatus.class);
    final SitterCalendar calendar = mock(SitterCalendar.class);
    final SitterDirectoryController controller =
            new SitterDirectoryController(applications, profiles, directory, status, calendar);

    private static SitterProfile profile(String id) {
        return SitterProfile.of(id, "tai-hang", BIO, List.of("Birds"), List.of(PetType.BIRD), Money.hkd(6_000), 5);
    }

    private void approved(String... ids) {
        when(applications.findApprovedSitterIds()).thenReturn(List.of(ids));
        for (String id : ids) when(profiles.findBySitterId(id)).thenReturn(Optional.of(profile(id)));
        when(directory.all()).thenReturn(List.of(new AccountDirectory.Entry("wing", "Wing Chan", "SITTER", "")));
    }

    @Test
    void noApprovedSittersMeansAnEmptyList() {
        when(applications.findApprovedSitterIds()).thenReturn(List.of());
        assertThat(controller.list(null, null)).isEmpty();
    }

    @Test
    void approvedSittersWithAProfileAreListedByNameOrIdAndSuspendedOnesAreLeftOut() {
        approved("wing", "u-1", "ghost");
        when(profiles.findBySitterId("ghost")).thenReturn(Optional.empty());
        when(status.suspended("u-1")).thenReturn(true);

        assertThat(controller.list(null, null)).extracting(SitterDirectoryController.SitterListing::name)
                .containsExactly("Wing Chan");
    }

    @Test
    void aSitterWithNoDirectoryEntryIsShownByTheirId() {
        approved("u-2");
        assertThat(controller.list(null, null)).extracting(SitterDirectoryController.SitterListing::name)
                .containsExactly("u-2");
    }

    @Test
    void whenDatesAreGivenOnlyFreeSittersRemain() {
        approved("wing", "u-3");
        LocalDate start = LocalDate.of(2027, 1, 1);
        LocalDate end = LocalDate.of(2027, 1, 3);
        doThrow(new SitterUnavailableException(start, end)).when(calendar).requireAvailable(Mockito.eq("u-3"), any(), any());

        assertThat(controller.list(start, end)).extracting(SitterDirectoryController.SitterListing::id)
                .containsExactly("wing");
    }

    @Test
    void oneSitterIsFoundByIdOnlyWhenApprovedProfiledAndActive() {
        approved("wing");
        when(profiles.findBySitterId("nobody")).thenReturn(Optional.empty());

        assertThat(controller.get("wing").getBody().name()).isEqualTo("Wing Chan");
        assertThat(controller.get("nobody").getStatusCode().value()).isEqualTo(404);

        when(applications.findApprovedSitterIds()).thenReturn(List.of("wing", "nobody"));
        assertThat(controller.get("nobody").getStatusCode().value()).isEqualTo(404);
        when(status.suspended("wing")).thenReturn(true);
        assertThat(controller.get("wing").getStatusCode().value()).isEqualTo(404);
    }
}
