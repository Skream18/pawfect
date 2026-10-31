package hk.pawfect.review.notification;
import hk.pawfect.review.account.AccountDirectory;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.review.ReviewProblem;

import hk.pawfect.shared.Actor;
import org.junit.jupiter.api.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class EmailSetupServiceTest {
    AccountStatus moderation=mock(AccountStatus.class);AccountDirectory directory=mock(AccountDirectory.class);EmailGateway gateway=mock(EmailGateway.class);
    EmailSetupService service=new EmailSetupService(moderation,directory,gateway);
    Actor admin=Actor.admin("sam");
    @BeforeEach void setup() {when(gateway.send(anyString(),anyString(),anyString())).thenReturn(new EmailGateway.Receipt("<test@example.test>","250 accepted"));when(directory.find("revan")).thenReturn(new AccountDirectory.Entry("revan","Revan","OWNER","revan@example.test"));}
    @Test void statusDoesNotExposeCredentials() {assertThat(service.setup(admin).configured()).isFalse();when(gateway.configured()).thenReturn(true);assertThat(service.setup(admin).configured()).isTrue();}
    @Test void unconfiguredSenderCannotClaimSuccessfulDelivery() {assertThatThrownBy(() -> service.test(admin,"revan")).isInstanceOf(ReviewProblem.class);verify(gateway,never()).send(anyString(),anyString(),anyString());}
    @Test void testsUseTheServerRecipientAndClearlyLabelTheEmail() {when(gateway.configured()).thenReturn(true);assertThat(service.test(admin,"revan").status()).isEqualTo("ACCEPTED");verify(gateway).send(eq("revan@example.test"),startsWith("Pawfect email setup test [PF-"),contains("No report or account action was taken"));}
    @Test void authorizationAndProviderFailuresAreReportedHonestly() {var owner=Actor.owner("mei");doThrow(ReviewProblem.forbidden("Only admins.")).when(moderation).requireAdmin(owner);assertThatThrownBy(() -> service.test(owner,"revan")).isInstanceOf(ReviewProblem.class);when(gateway.configured()).thenReturn(true);doThrow(new IllegalStateException("secret")).when(gateway).send(anyString(),anyString(),anyString());assertThatThrownBy(() -> service.test(admin,"revan")).isInstanceOf(ReviewProblem.class).hasMessageNotContaining("secret");}
    @Test void missingAndDemoRecipientsAreRejected() {when(gateway.configured()).thenReturn(true);for(String address:java.util.Arrays.asList(null,"","revan@demo.pawfect.hk")){when(directory.find("revan")).thenReturn(new AccountDirectory.Entry("revan","Revan","OWNER",address));assertThatThrownBy(() -> service.test(admin,"revan")).isInstanceOf(ReviewProblem.class);}}
    @Test void missingProviderReceiptCannotBeClaimedAsAccepted() {when(gateway.configured()).thenReturn(true);when(gateway.send(anyString(),anyString(),anyString())).thenReturn(null);assertThatThrownBy(() -> service.test(admin,"revan")).isInstanceOf(ReviewProblem.class);}

    @Test void optionalGoodnightNoteIsIncludedOnlyForTheRequestedTest() {
        when(gateway.configured()).thenReturn(true);
        when(directory.find("shahmeer")).thenReturn(new AccountDirectory.Entry("shahmeer","Shahmeer","SITTER","shahmeer@example.test"));
        service.test(admin,"shahmeer","Goodnight, Shahmeer!");
        verify(gateway).send(eq("shahmeer@example.test"),startsWith("Pawfect email setup test"),contains("Goodnight, Shahmeer!"));
        assertThatThrownBy(() -> service.test(admin,"shahmeer","x".repeat(201))).isInstanceOf(ReviewProblem.class);
    }

}
