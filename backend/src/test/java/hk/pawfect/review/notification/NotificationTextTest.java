package hk.pawfect.review.notification;
import hk.pawfect.review.persistence.ReportEntity;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;
class NotificationTextTest {
    @ParameterizedTest
    @CsvSource({"DISMISS,false", "WARN,false", "WARN,true", "SUSPEND,false", "SUSPEND,true", "REMOVE_REVIEW,true"})
    void explainsDecisionWithoutConfusingReporterAndTarget(String resolution, boolean removed) {
        var report = new ReportEntity();
        report.id="report-123"; report.reporterId="lin"; report.reason="SAFETY_VIOLATION";
        report.resolution=resolution; report.reviewRemoved=removed; report.decision="Evidence reviewed carefully.";
        String reporter=NotificationText.format(report,"lin","Lin");
        String target=NotificationText.format(report,"wing","Wing");
        assertTrue(reporter.startsWith("Dear Lin,"));
        assertTrue(target.startsWith("Dear Wing,"));
        assertTrue(reporter.contains("Report reference: report-123"));
        assertTrue(reporter.contains("Safety violation"));
        assertTrue(reporter.contains(report.decision));
        assertTrue(target.contains("request a review"));
        assertTrue(reporter.endsWith("Pet care, with peace of mind."));
        if (resolution.equals("SUSPEND")) {
            assertTrue(target.contains("Your Pawfect account has been suspended"));
            assertFalse(reporter.contains("Your Pawfect account has been suspended"));
        }
        if (removed) assertTrue(target.contains("replacement review cannot be submitted"));
        if (resolution.equals("DISMISS")) assertTrue(reporter.contains("No moderation action was taken"));
    }
}
