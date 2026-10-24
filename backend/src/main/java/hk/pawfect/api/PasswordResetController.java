package hk.pawfect.api;

import hk.pawfect.account.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

/** Reset Password. No actor header: the caller is not signed in. */
@RestController
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {

    private final PasswordResetService resets;
    private final Clock clock;

    public PasswordResetController(PasswordResetService resets, Clock clock) {
        this.resets = resets;
        this.clock = clock;
    }

    @PostMapping
    @Operation(operationId = "requestPasswordReset", summary = "Email a reset code if the address is registered")
    public MessageResponse request(@Valid @RequestBody EmailRequest request) {
        return new MessageResponse(resets.request(request.email(), clock.instant()));
    }

    @PostMapping("/confirm")
    @Operation(operationId = "confirmPasswordReset", summary = "Set a new password with the emailed code")
    public MessageResponse confirm(@Valid @RequestBody ConfirmRequest request) {
        resets.confirm(request.email(), request.code(), request.newPassword(), clock.instant());
        return new MessageResponse(PasswordResetService.UPDATED);
    }

    public record EmailRequest(@NotBlank String email) {
    }

    public record ConfirmRequest(@NotBlank String email, @NotBlank String code, @NotBlank String newPassword) {
    }

    public record MessageResponse(String message) {
    }
}
