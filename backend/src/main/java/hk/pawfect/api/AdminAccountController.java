package hk.pawfect.api;

import hk.pawfect.account.AccountDeletion;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.shared.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admins can delete an account and everything attached to it. */
@RestController
@RequestMapping("/api/admin/accounts")
public class AdminAccountController {

    private final AccountDeletion deletion;
    private final AccountStatus status;
    private final ActorResolver actors;

    public AdminAccountController(AccountDeletion deletion, AccountStatus status, ActorResolver actors) {
        this.deletion = deletion;
        this.status = status;
        this.actors = actors;
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "deleteAccount", summary = "Delete an account and all its data (admin only)")
    public ResponseEntity<Void> delete(
            @PathVariable String id,
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor admin = actors.parse(actorHeader);
        status.requireAdmin(admin);
        if (admin.userId().equals(id)) {
            throw new IllegalArgumentException("You can't delete your own account.");
        }
        deletion.delete(id);
        status.forget(id);
        return ResponseEntity.noContent().build();
    }
}
