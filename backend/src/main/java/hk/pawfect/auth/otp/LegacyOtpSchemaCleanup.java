package hk.pawfect.auth.otp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * One-time fix for databases created by the first version of the auth module. Hibernate then stored
 * {@code auth_otp_challenges.purpose} and {@code .status} as enums, and PostgreSQL added check constraints listing
 * the values of that time. Newer values (RESET_PASSWORD, COMPLETED) would be rejected, so this drops those two
 * constraints at startup. {@code ddl-auto: update} never removes constraints itself.
 *
 * <p>Safe to run every time: it does nothing when the constraints are already gone, on a fresh database, or on a
 * database other than PostgreSQL (the tests use H2).
 */
@Component
public class LegacyOtpSchemaCleanup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LegacyOtpSchemaCleanup.class);
    private static final List<String> LEGACY_CONSTRAINTS = List.of(
            "auth_otp_challenges_status_check",
            "auth_otp_challenges_purpose_check");

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    public LegacyOtpSchemaCleanup(DataSource dataSource) {
        this.dataSource = dataSource;
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (!isPostgres()) return;
            for (String constraint : LEGACY_CONSTRAINTS) {
                Integer found = jdbc.queryForObject(
                        "select count(*) from pg_constraint where conname = ?", Integer.class, constraint);
                if (found != null && found > 0) {
                    jdbc.execute("alter table auth_otp_challenges drop constraint if exists " + constraint);
                    log.info("Removed old database rule {} so new sign-in code states can be saved", constraint);
                }
            }
        } catch (RuntimeException | SQLException e) {
            log.warn("Couldn't check the old auth_otp_challenges rules ({}). If saving codes fails, run: "
                    + "DROP TABLE IF EXISTS auth_otp_challenges;", e.getMessage());
        }
    }

    private boolean isPostgres() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData().getDatabaseProductName().toLowerCase().contains("postgres");
        }
    }
}
