package hk.pawfect.auth.web;

import hk.pawfect.auth.otp.OtpPurpose;
import hk.pawfect.auth.user.UserAccount;
import hk.pawfect.shared.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Request and response bodies of the /api/auth endpoints. */
public final class AuthDtos {

    private AuthDtos() {
    }

    @Schema(name = "OtpCodeRequest",
            description = "Email a one-time code: to sign up (REGISTER) or to choose a new password (RESET_PASSWORD). Also used to resend.")
    public record OtpCodeRequest(
            @NotBlank @Size(max = 254) String email,
            @NotNull OtpPurpose purpose,
            @Schema(description = "Required for REGISTER: OWNER or SITTER. Ignored for RESET_PASSWORD.") Role role) {
    }

    @Schema(name = "OtpCodeSent", description = "A code was emailed. Offer \"Resend\" once resendAt has passed.")
    public record OtpCodeSent(String email, Instant expiresAt, Instant resendAt, int codeLength) {
    }

    @Schema(name = "OtpVerifyRequest", description = "The code from the email.")
    public record OtpVerifyRequest(
            @NotBlank @Size(max = 254) String email,
            @NotNull OtpPurpose purpose,
            @NotBlank @Pattern(regexp = "\\d{4,10}", message = "must be the digits from the email") String code) {
    }

    @Schema(name = "CodeTicket",
            description = "Proof the right code was entered. Send it once, with the password (and name for sign-up), before expiresAt.")
    public record CodeTicket(String ticket, String email, OtpPurpose purpose, Instant expiresAt) {
    }

    @Schema(name = "RegisterRequest", description = "Sign-up, last step: creates the account and signs in.")
    public record RegisterRequest(
            @NotBlank String ticket,
            @NotBlank @Size(max = 120) String name,
            @NotNull @Size(max = 128) String password) {
    }

    @Schema(name = "PasswordResetRequest", description = "\"Forgot password?\", last step: sets the new password and signs in.")
    public record PasswordResetRequest(
            @NotBlank String ticket,
            @NotNull @Size(max = 128) String password) {
    }

    @Schema(name = "LoginRequest", description = "Log in with the email and password chosen at sign-up.")
    public record LoginRequest(
            @NotBlank @Size(max = 254) String email,
            @NotNull @Size(max = 128) String password) {
    }

    @Schema(name = "AuthToken", description = "Send accessToken as `Authorization: Bearer <accessToken>` on API calls.")
    public record AuthToken(String accessToken, String tokenType, long expiresIn, Instant expiresAt, AuthUser user) {
    }

    @Schema(name = "AuthUser", description = "The signed-in person.")
    public record AuthUser(String id, String email, String name, Role role, boolean emailVerified, boolean googleLinked) {

        public static AuthUser of(UserAccount account) {
            return new AuthUser(account.getId(), account.getEmail(), account.getDisplayName(), account.getRole(),
                    account.isEmailVerified(), account.getGoogleSubject() != null);
        }
    }

    @Schema(name = "UpdateProfileRequest", description = "Change the name shown on the signed-in account.")
    public record UpdateProfileRequest(@NotBlank @Size(max = 120) String name) {
    }

    @Schema(name = "AuthProviders", description = "Which sign-in methods this server offers.")
    public record AuthProviders(
            boolean emailPassword,
            boolean google,
            @Schema(description = "Open in the browser (full-page navigation), adding ?role=OWNER or ?role=SITTER when signing up.")
            String googleAuthorizationUrl) {
    }
}
