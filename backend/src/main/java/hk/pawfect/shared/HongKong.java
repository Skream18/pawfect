package hk.pawfect.shared;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class HongKong {

    public static final ZoneId ZONE = ZoneId.of("Asia/Hong_Kong");

    private HongKong() {
    }

    public static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }
}
