package hk.pawfect.account;

import hk.pawfect.shared.Role;

import java.util.Locale;
import java.util.Objects;

/** A registered person. Password reset changes the hash; sign-in itself still uses the actor header. */
public final class Account {

    private final String id;
    private final String email;
    private final String name;
    private final Role role;
    private String passwordHash;
    private final boolean activated;

    private Account(String id, String email, String name, Role role, String passwordHash, boolean activated) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("An account needs an id");
        this.id = id;
        this.email = normalizeEmail(email);
        if (name == null || name.isBlank()) throw new IllegalArgumentException("An account needs a name");
        this.name = name.trim();
        this.role = Objects.requireNonNull(role, "role");
        this.passwordHash = requireHash(passwordHash);
        this.activated = activated;
    }

    public static Account activated(String id, String email, String name, Role role, String passwordHash) {
        return new Account(id, email, name, role, passwordHash, true);
    }

    public static Account reconstitute(String id, String email, String name, Role role, String passwordHash,
                                       boolean activated) {
        return new Account(id, email, name, role, passwordHash, activated);
    }

    public static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) throw new IllegalArgumentException("Enter a valid email address.");
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = requireHash(passwordHash);
    }

    private static String requireHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("A password hash is required");
        }
        return passwordHash;
    }

    public String id() {
        return id;
    }

    public String email() {
        return email;
    }

    public String name() {
        return name;
    }

    public Role role() {
        return role;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public boolean activated() {
        return activated;
    }
}
