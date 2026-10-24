package hk.pawfect.verification;

import hk.pawfect.shared.IllegalTransitionException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class BackgroundCheck {

    private final String id;
    private final BackgroundCheckMethod method;
    private final Instant startedAt;
    private BackgroundCheckStatus status = BackgroundCheckStatus.PENDING;
    private Instant completedAt;

    BackgroundCheck(BackgroundCheckMethod method, Instant startedAt) {
        this(UUID.randomUUID().toString(), method, startedAt);
    }

    private BackgroundCheck(String id, BackgroundCheckMethod method, Instant startedAt) {
        this.id = Objects.requireNonNull(id);
        this.method = Objects.requireNonNull(method);
        this.startedAt = Objects.requireNonNull(startedAt);
    }

    public static BackgroundCheck reconstitute(String id, BackgroundCheckMethod method, BackgroundCheckStatus status,
                                               Instant startedAt, Instant completedAt) {
        BackgroundCheck check = new BackgroundCheck(id, method, startedAt);
        check.status = status;
        check.completedAt = completedAt;
        return check;
    }

    void record(boolean passed, Instant now) {
        if (status != BackgroundCheckStatus.PENDING) {
            throw new IllegalTransitionException(passed ? BackgroundCheckStatus.PASSED : BackgroundCheckStatus.FAILED, status);
        }
        status = passed ? BackgroundCheckStatus.PASSED : BackgroundCheckStatus.FAILED;
        completedAt = now;
    }

    public String id() {
        return id;
    }

    public BackgroundCheckMethod method() {
        return method;
    }

    public BackgroundCheckStatus status() {
        return status;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public Instant completedAt() {
        return completedAt;
    }
}
