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
        this.id = UUID.randomUUID().toString();
        this.method = Objects.requireNonNull(method);
        this.startedAt = startedAt;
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
