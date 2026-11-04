package hk.pawfect.verification.persistence;

import hk.pawfect.verification.BackgroundCheckMethod;
import hk.pawfect.verification.BackgroundCheckStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;
import java.util.Objects;

@Embeddable
public class BackgroundCheckEmbeddable {

    @Column(nullable = false)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BackgroundCheckMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BackgroundCheckStatus status;

    @Column(nullable = false)
    private Instant startedAt;

    private Instant completedAt;

    protected BackgroundCheckEmbeddable() {
    }

    public BackgroundCheckEmbeddable(String id, BackgroundCheckMethod method, BackgroundCheckStatus status,
                                     Instant startedAt, Instant completedAt) {
        this.id = id;
        this.method = method;
        this.status = status;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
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

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof BackgroundCheckEmbeddable check)) return false;
        return Objects.equals(id, check.id) && method == check.method && status == check.status
                && Objects.equals(startedAt, check.startedAt) && Objects.equals(completedAt, check.completedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, method, status, startedAt, completedAt);
    }
}
