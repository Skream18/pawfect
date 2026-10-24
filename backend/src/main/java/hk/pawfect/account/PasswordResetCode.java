package hk.pawfect.account;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A single-use reset code. The database stores the hash, never the digits that were emailed. */
public final class PasswordResetCode {

    private final String id;
    private final String accountId;
    private final String codeHash;
    private final Instant sentAt;
    private final Instant expiresAt;
    private int tries;
    private boolean consumed;

    private PasswordResetCode(String id, String accountId, String codeHash, Instant sentAt, Instant expiresAt,
                              int tries, boolean consumed) {
        this.id = Objects.requireNonNull(id);
        this.accountId = Objects.requireNonNull(accountId);
        this.codeHash = Objects.requireNonNull(codeHash);
        this.sentAt = Objects.requireNonNull(sentAt);
        this.expiresAt = Objects.requireNonNull(expiresAt);
        this.tries = tries;
        this.consumed = consumed;
    }

    public static PasswordResetCode issue(String accountId, String codeHash, Instant sentAt, Instant expiresAt) {
        return new PasswordResetCode(UUID.randomUUID().toString(), accountId, codeHash, sentAt, expiresAt, 0, false);
    }

    public static PasswordResetCode reconstitute(String id, String accountId, String codeHash, Instant sentAt,
                                                 Instant expiresAt, int tries, boolean consumed) {
        return new PasswordResetCode(id, accountId, codeHash, sentAt, expiresAt, tries, consumed);
    }

    public void recordFailure() {
        tries++;
    }

    public void consume() {
        consumed = true;
    }

    public String id() {
        return id;
    }

    public String accountId() {
        return accountId;
    }

    public String codeHash() {
        return codeHash;
    }

    public Instant sentAt() {
        return sentAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public int tries() {
        return tries;
    }

    public boolean consumed() {
        return consumed;
    }
}
