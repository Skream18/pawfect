package hk.pawfect.shared;

import java.util.Objects;

public record Actor(Role role, String userId) {

    public Actor {
        Objects.requireNonNull(role, "role");
        if (userId == null || userId.isBlank()) throw new IllegalArgumentException("userId is required");
    }

    public static Actor owner(String userId) {
        return new Actor(Role.OWNER, userId);
    }

    public static Actor sitter(String userId) {
        return new Actor(Role.SITTER, userId);
    }

    public static Actor admin(String userId) {
        return new Actor(Role.ADMIN, userId);
    }

    public boolean is(Role role, String userId) {
        return this.role == role && this.userId.equals(userId);
    }
}
