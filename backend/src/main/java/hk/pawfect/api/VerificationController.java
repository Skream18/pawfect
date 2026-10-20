package hk.pawfect.api;

import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Role;
import hk.pawfect.verification.VerificationApplication;
import hk.pawfect.verification.VerificationRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/verification-applications")
public class VerificationController {

    private final VerificationRepository repository;
    private final ActorResolver actors;
    private final Clock clock;

    public VerificationController(VerificationRepository repository, ActorResolver actors, Clock clock) {
        this.repository = repository;
        this.actors = actors;
        this.clock = clock;
    }

    @GetMapping
    @Operation(operationId = "listVerificationApplications",
            summary = "All applications for admins; a sitter's own applications for sitters")
    public List<VerificationApplicationView> list(
            @Parameter(description = ActorResolver.HEADER_DESCRIPTION) @RequestHeader(ActorResolver.HEADER) String actorHeader) {
        Actor actor = actors.parse(actorHeader);
        Instant now = clock.instant();
        return repository.findAll().stream()
                .filter(a -> visibleTo(a, actor))
                .map(a -> VerificationApplicationView.of(a, actor, now))
                .toList();
    }

    private static boolean visibleTo(VerificationApplication application, Actor actor) {
        return actor.role() == Role.ADMIN || actor.is(Role.SITTER, application.sitterId());
    }
}
