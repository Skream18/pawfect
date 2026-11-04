package hk.pawfect.auth.command;

import hk.pawfect.auth.AuthException;
import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.otp.OtpPurpose;
import hk.pawfect.auth.otp.OtpService;
import hk.pawfect.auth.provider.AuthResult;
import hk.pawfect.auth.provider.AuthenticationProviders;
import hk.pawfect.auth.provider.EmailAuth;
import hk.pawfect.auth.provider.EmailPasswordCredentials;
import hk.pawfect.auth.provider.GoogleAuth;
import hk.pawfect.auth.provider.ThirdPartyCredentials;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountService;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Command pattern of report sections 4.3.3 and 5.1: the Invoker runs a command, the command forwards the request
 * to the single UserController (the Receiver), and the UserController carries it out, reaching sign-in methods only
 * through the AuthenticationService abstraction. The services behind it are Mockito mocks; the full flows over HTTP
 * are covered by AuthOtpFlowTest.
 */
class CommandPatternTest {

    private static final UserAccount MEI = new UserAccount("usr_1", "mei@example.com", "Mei", Role.OWNER, true, Instant.now());

    private final UserAccountService users = mock(UserAccountService.class);
    private final OtpService otp = mock(OtpService.class);
    private final JwtTokenService tokens = mock(JwtTokenService.class);
    private final AuthenticationProviders providers =
            new AuthenticationProviders(List.of(new EmailAuth(users, tokens), new GoogleAuth(users, tokens)));
    private final UserController userController = new UserController(users, otp, providers);
    private final Invoker invoker = new Invoker();

    @Test
    void theInvokerRunsWhateverCommandItIsGiven() {
        Command<String> command = () -> "done";

        assertThat(invoker.execute(command)).isEqualTo("done");
    }

    @Test
    void theInvokerKeepsAListOfCommandsWithoutTheirArguments() {
        when(users.authenticateWithPassword("mei@example.com", "correct-horse-1")).thenReturn(MEI);

        invoker.execute(new CmdLogin(userController, new EmailPasswordCredentials("mei@example.com", "correct-horse-1")));

        assertThat(invoker.getHistory()).hasSize(1);
        assertThat(invoker.getHistory().get(0)).endsWith(" CmdLogin").doesNotContain("correct-horse-1");
    }

    @Test
    void invokerAndUserControllerAreReachableAsSingletons() {
        assertThat(Invoker.getInstance()).isSameAs(invoker);
        assertThat(UserController.getInstance()).isSameAs(userController);
    }

    @Test
    void cmdRegisterChecksTheDetailsThenUsesTheTicketThenCreatesTheAccount() {
        when(otp.redeemTicket("ticket-1", OtpPurpose.REGISTER))
                .thenReturn(new OtpService.RedeemedTicket("mei@example.com", Role.OWNER));
        when(users.registerWithPassword("mei@example.com", Role.OWNER, "Mei", "correct-horse-1")).thenReturn(MEI);

        UserAccount account = invoker.execute(new CmdRegister(userController, "ticket-1", "Mei", "correct-horse-1"));

        assertThat(account).isSameAs(MEI);
        InOrder order = inOrder(users, otp);
        order.verify(users).checkRegistrationDetails("Mei", "correct-horse-1");
        order.verify(otp).redeemTicket("ticket-1", OtpPurpose.REGISTER);
        order.verify(users).registerWithPassword("mei@example.com", Role.OWNER, "Mei", "correct-horse-1");
    }

    @Test
    void cmdRegisterKeepsTheTicketWhenTheDetailsAreWrong() {
        doThrow(new AuthException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "Use at least 8 characters."))
                .when(users).checkRegistrationDetails("Mei", "short");

        assertThatThrownBy(() -> invoker.execute(new CmdRegister(userController, "ticket-1", "Mei", "short")))
                .isInstanceOf(AuthException.class);
        verify(otp, never()).redeemTicket(anyString(), any());
    }

    @Test
    void cmdLoginWithEmailAndPasswordGoesThroughEmailAuth() {
        when(users.authenticateWithPassword("mei@example.com", "correct-horse-1")).thenReturn(MEI);

        AuthResult result = invoker.execute(new CmdLogin(userController, new EmailPasswordCredentials("mei@example.com", "correct-horse-1")));

        assertThat(result.account()).isSameAs(MEI);
        assertThat(result.provider()).isEqualTo("email");
        verify(tokens).issue(MEI);
    }

    @Test
    void cmdLoginPassesOnInvalidEmailOrPassword() {
        when(users.authenticateWithPassword("mei@example.com", "wrong"))
                .thenThrow(new AuthException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Email or password is incorrect."));

        assertThatThrownBy(() -> invoker.execute(new CmdLogin(userController, new EmailPasswordCredentials("mei@example.com", "wrong"))))
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo("BAD_CREDENTIALS"));
    }

    @Test
    void cmdLoginThroughGoogleGoesThroughGoogleAuth() {
        when(users.resolveGoogleUser("g-1", "mei@example.com", true, "Mei", Role.OWNER)).thenReturn(MEI);

        AuthResult result = invoker.execute(new CmdLogin(userController,
                new ThirdPartyCredentials("google", "g-1", "mei@example.com", true, "Mei", Role.OWNER)));

        assertThat(result.account()).isSameAs(MEI);
        assertThat(result.provider()).isEqualTo("google");
    }

    @Test
    void anUnknownThirdPartyProviderIsRefused() {
        assertThatThrownBy(() -> invoker.execute(new CmdLogin(userController,
                new ThirdPartyCredentials("facebook", "fb-1", "mei@example.com", true, "Mei", Role.OWNER))))
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo("PROVIDER_NOT_SUPPORTED"));
    }

    @Test
    void cmdUpdatePasswordChecksThePasswordThenUsesTheTicketThenSetsIt() {
        when(otp.redeemTicket("ticket-2", OtpPurpose.RESET_PASSWORD))
                .thenReturn(new OtpService.RedeemedTicket("mei@example.com", null));
        when(users.resetPassword("mei@example.com", "brand-new-password")).thenReturn(MEI);

        UserAccount account = invoker.execute(new CmdUpdatePassword(userController, "ticket-2", "brand-new-password"));

        assertThat(account).isSameAs(MEI);
        InOrder order = inOrder(users, otp);
        order.verify(users).checkNewPassword("brand-new-password");
        order.verify(otp).redeemTicket("ticket-2", OtpPurpose.RESET_PASSWORD);
        order.verify(users).resetPassword("mei@example.com", "brand-new-password");
    }

    @Test
    void cmdRefreshTokenIssuesANewTokenForAnEnabledAccount() {
        when(users.findById("usr_1")).thenReturn(Optional.of(MEI));
        when(users.requireEnabled(MEI)).thenReturn(MEI);

        AuthResult result = invoker.execute(new CmdRefreshToken(userController, "usr_1"));

        assertThat(result.account()).isSameAs(MEI);
        verify(tokens).issue(MEI);
    }

    @Test
    void cmdRefreshTokenRefusesAnAccountThatNoLongerExists() {
        when(users.findById("usr_gone")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoker.execute(new CmdRefreshToken(userController, "usr_gone")))
                .isInstanceOfSatisfying(AuthException.class, e -> assertThat(e.code()).isEqualTo("INVALID_TOKEN"));
    }
}
