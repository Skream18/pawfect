package hk.pawfect.auth.otp;

import hk.pawfect.auth.config.AuthProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Hourly: deletes used and expired codes once they're older than {@code pawfect.auth.otp.retention}. */
@Component
public class OtpCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(OtpCleanupJob.class);

    private final OtpService otp;
    private final AuthProperties properties;

    public OtpCleanupJob(OtpService otp, AuthProperties properties) {
        this.otp = otp;
        this.properties = properties;
    }

    @Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT1H")
    public void run() {
        int deleted = otp.purgeOlderThan(properties.otp().retention());
        if (deleted > 0) log.info("Deleted {} old sign-in codes", deleted);
    }
}
