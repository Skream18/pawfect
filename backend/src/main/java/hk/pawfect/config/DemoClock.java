package hk.pawfect.config;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The application's clock: real time, plus an offset the demo controls can set so deadlines and stay dates can be
 * reached in a demo. The offset lives in memory, so it only affects this backend process and resets on restart.
 */
public class DemoClock extends Clock {

    private final Clock base;
    private final AtomicLong offsetMs = new AtomicLong();

    public DemoClock(Clock base) {
        this.base = base;
    }

    public long offsetMs() {
        return offsetMs.get();
    }

    public void setOffsetMs(long offset) {
        offsetMs.set(offset);
    }

    @Override
    public Instant instant() {
        return base.instant().plusMillis(offsetMs.get());
    }

    @Override
    public ZoneId getZone() {
        return base.getZone();
    }

    @Override
    public Clock withZone(ZoneId zone) {
        DemoClock outer = this;
        return new Clock() {
            @Override
            public Instant instant() {
                return outer.instant();
            }

            @Override
            public ZoneId getZone() {
                return zone;
            }

            @Override
            public Clock withZone(ZoneId other) {
                return outer.withZone(other);
            }
        };
    }
}
