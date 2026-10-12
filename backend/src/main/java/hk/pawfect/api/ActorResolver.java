package hk.pawfect.api;

import hk.pawfect.shared.Actor;
import hk.pawfect.shared.Role;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** Dev-only stand-in for authentication: reads who is asking from the X-Pawfect-Actor header. */
@Component
public class ActorResolver {

    public static final String HEADER = "X-Pawfect-Actor";
    public static final String HEADER_DESCRIPTION =
            "Dev-only stand-in for sign-in, as ROLE:userId (e.g. SITTER:wing). Replaced by real authentication later.";

    public Actor parse(String header) {
        if (header == null || !header.contains(":")) {
            throw new IllegalArgumentException(HEADER + " must look like ROLE:userId, e.g. SITTER:wing");
        }
        String[] parts = header.split(":", 2);
        try {
            return new Actor(Role.valueOf(parts[0].trim().toUpperCase(Locale.ROOT)), parts[1].trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(HEADER + " has an unknown role or empty user id: " + header);
        }
    }
}
