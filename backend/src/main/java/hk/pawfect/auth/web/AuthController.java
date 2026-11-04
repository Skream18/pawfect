package hk.pawfect.auth.web;

import hk.pawfect.auth.AuthException;
import hk.pawfect.auth.command.CmdLogin;
import hk.pawfect.auth.command.CmdRefreshToken;
import hk.pawfect.auth.command.CmdRegister;
import hk.pawfect.auth.command.CmdUpdatePassword;
import hk.pawfect.auth.command.Invoker;
import hk.pawfect.auth.command.UserController;
import hk.pawfect.auth.config.GoogleOAuth2ClientConfig;
import hk.pawfect.auth.config.SecurityConfig;
import hk.pawfect.auth.jwt.JwtTokenService;
import hk.pawfect.auth.otp.OtpCodes;
import hk.pawfect.auth.otp.OtpService;
import hk.pawfect.auth.provider.AuthResult;
import hk.pawfect.auth.provider.EmailPasswordCredentials;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.auth.user.UserAccountService;
import hk.pawfect.auth.web.AuthDtos.AuthProviders;
import hk.pawfect.auth.web.AuthDtos.AuthToken;
import hk.pawfect.auth.web.AuthDtos.AuthUser;
import hk.pawfect.auth.web.AuthDtos.CodeTicket;
import hk.pawfect.auth.web.AuthDtos.LoginRequest;
import hk.pawfect.auth.web.AuthDtos.OtpCodeRequest;
import hk.pawfect.auth.web.AuthDtos.OtpCodeSent;
import hk.pawfect.auth.web.AuthDtos.OtpVerifyRequest;
import hk.pawfect.auth.web.AuthDtos.PasswordResetRequest;
import hk.pawfect.auth.web.AuthDtos.RegisterRequest;
import hk.pawfect.auth.web.AuthDtos.UpdateProfileRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign-up, log-in and password reset.
 * <ul>
 *   <li>Sign up: POST /otp/request (REGISTER) → POST /otp/verify → POST /register with name and password.</li>
 *   <li>Log in: POST /login with email and password.</li>
 *   <li>Forgot password: POST /otp/request (RESET_PASSWORD) → POST /otp/verify → POST /password/reset.</li>
 *   <li>Google: the browser opens {@code /api/auth/oauth2/authorize/google} and comes back with the JWT.</li>
 * </ul>
 * Register, log-in, password update and token refresh use the Command pattern (report sections 4.3.3 and 5.1): each
 * request becomes a command ({@link CmdRegister}, {@link CmdLogin}, {@link CmdUpdatePassword}, {@link CmdRefreshToken})
 * that the {@link Invoker} runs against the single {@link UserController}. This controller is the Client.
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final OtpService otp;
    private final OtpCodes codes;
    private final JwtTokenService tokens;
    private final UserAccountService users;
    private final ObjectProvider<ClientRegistrationRepository> clientRegistrations;
    private final Invoker invoker;
    private final UserController userController;

    public AuthController(OtpService otp, OtpCodes codes, JwtTokenService tokens, UserAccountService users,
                          ObjectProvider<ClientRegistrationRepository> clientRegistrations,
                          Invoker invoker, UserController userController) {
        this.otp = otp;
        this.codes = codes;
        this.tokens = tokens;
        this.users = users;
        this.clientRegistrations = clientRegistrations;
        this.invoker = invoker;
        this.userController = userController;
    }

    @PostMapping("/otp/request")
    @Operation(operationId = "requestOtpCode", summary = "Email a one-time code for sign-up or password reset (also used to resend)")
    public ResponseEntity<OtpCodeSent> requestCode(@Valid @RequestBody OtpCodeRequest body) {
        OtpService.CodeSent sent = otp.requestCode(body.email(), body.purpose(), body.role());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(new OtpCodeSent(sent.email(), sent.expiresAt(), sent.resendAt(), codes.length()));
    }

    @PostMapping("/otp/verify")
    @Operation(operationId = "verifyOtpCode", summary = "Check the emailed code; returns a single-use ticket for the next step")
    public CodeTicket verifyCode(@Valid @RequestBody OtpVerifyRequest body) {
        OtpService.Ticket ticket = otp.verifyCode(body.email(), body.purpose(), body.code());
        return new CodeTicket(ticket.value(), ticket.email(), ticket.purpose(), ticket.expiresAt());
    }

    @PostMapping("/register")
    @Operation(operationId = "register", summary = "Sign-up, last step: name and password; creates the account and signs in")
    public AuthToken register(@Valid @RequestBody RegisterRequest body) {
        UserAccount account = invoker.execute(new CmdRegister(userController, body.ticket(), body.name(), body.password()));
        return tokenFor(account);
    }

    @PostMapping("/login")
    @Operation(operationId = "login", summary = "Log in with email and password")
    public AuthToken login(@Valid @RequestBody LoginRequest body) {
        return tokenFor(invoker.execute(new CmdLogin(userController, new EmailPasswordCredentials(body.email(), body.password()))));
    }

    @PostMapping("/password/reset")
    @Operation(operationId = "resetPassword", summary = "Forgot password, last step: set a new password and sign in")
    public AuthToken resetPassword(@Valid @RequestBody PasswordResetRequest body) {
        return tokenFor(invoker.execute(new CmdUpdatePassword(userController, body.ticket(), body.password())));
    }

    @PostMapping("/token/refresh")
    @Operation(operationId = "refreshToken", summary = "A fresh access token for the signed-in user, before the current one expires")
    public AuthToken refreshToken(@AuthenticationPrincipal Jwt jwt) {
        return tokenFor(invoker.execute(new CmdRefreshToken(userController, jwt.getSubject())));
    }

    @GetMapping("/me")
    @Operation(operationId = "currentUser", summary = "The signed-in user, from the Bearer token")
    public AuthUser me(@AuthenticationPrincipal Jwt jwt) {
        UserAccount account = users.findById(jwt.getSubject())
                .orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "This account no longer exists. Sign in again."));
        users.requireEnabled(account);
        return AuthUser.of(account);
    }

    @PatchMapping("/me")
    @Operation(operationId = "updateCurrentUser", summary = "Change the signed-in user's name")
    public AuthUser updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest body) {
        return AuthUser.of(users.rename(jwt.getSubject(), body.name()));
    }

    @GetMapping("/providers")
    @Operation(operationId = "authProviders", summary = "Sign-in methods this server offers")
    public AuthProviders providers() {
        boolean google = clientRegistrations.getIfAvailable() != null;
        return new AuthProviders(true, google,
                google ? SecurityConfig.AUTHORIZE_BASE_URI + "/" + GoogleOAuth2ClientConfig.REGISTRATION_ID : null);
    }

    private AuthToken tokenFor(AuthResult result) {
        JwtTokenService.IssuedToken token = result.token();
        return new AuthToken(token.value(), "Bearer", token.expiresInSeconds(), token.expiresAt(), AuthUser.of(result.account()));
    }

    private AuthToken tokenFor(UserAccount account) {
        JwtTokenService.IssuedToken token = tokens.issue(account);
        return new AuthToken(token.value(), "Bearer", token.expiresInSeconds(), token.expiresAt(), AuthUser.of(account));
    }
}
