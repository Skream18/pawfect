package hk.pawfect.review.api;
import java.time.Instant;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;
public final class ReviewViews {
    private ReviewViews() {}
    public static org.springframework.data.domain.PageRequest pageRequest(int page,int size) {
        if(page<0||size<1||size>100) throw ReviewProblem.bad("Use a non-negative page and a size from 1 to 100.");
        return org.springframework.data.domain.PageRequest.of(page,size);
    }
    public enum Reason { SERVICE_DISPUTE, SAFETY_VIOLATION, CONTENT_VIOLATION }
    public enum Resolution { DISMISS, REMOVE_REVIEW, WARN, SUSPEND }
    public enum Status { PENDING, RESOLVED }
    public record ReviewRequest(@tools.jackson.databind.annotation.JsonDeserialize(as=java.math.BigDecimal.class) @Schema(requiredMode=REQUIRED, type="integer", minimum="1", maximum="5") Number rating, String comment) {}
    public record ReviewView(@Schema(requiredMode=REQUIRED) String id, @Schema(requiredMode=REQUIRED) String bookingId,
      @Schema(requiredMode=REQUIRED) String sitterId, @Schema(requiredMode=REQUIRED) String ownerName,
      @Schema(requiredMode=REQUIRED) int rating, String comment, @Schema(requiredMode=REQUIRED) Instant createdAt, Instant removedAt) {}
    public record BookingReview(ReviewView review, @Schema(requiredMode=REQUIRED) boolean reviewRecorded) {}
    public record Summary(@Schema(requiredMode=REQUIRED) String sitterId, @Schema(requiredMode=REQUIRED) int reviewCount, Double averageRating, @Schema(requiredMode=REQUIRED) boolean suspended,
      @Schema(requiredMode=REQUIRED) List<ReviewView> reviews) {}
    public record EvidenceInput(String name, String type, int size, String dataUrl) {}
    public record ReportRequest(String reviewId, String userId, Reason reason, String details, List<EvidenceInput> evidence) {}
    public record ResolveRequest(Resolution resolution, String decision, Boolean removeReview) {}
    public record EvidenceView(@Schema(requiredMode=REQUIRED) String id, @Schema(requiredMode=REQUIRED) String name,
      @Schema(requiredMode=REQUIRED) String type, @Schema(requiredMode=REQUIRED) int size) {}
    public record ReportView(@Schema(requiredMode=REQUIRED) String id, @Schema(requiredMode=REQUIRED) String reporterId,
      @Schema(requiredMode=REQUIRED) String reporterName, @Schema(requiredMode=REQUIRED) String reportedUserId,
      @Schema(requiredMode=REQUIRED) String targetName, String reviewId, String reviewText, Integer rating,
      @Schema(requiredMode=REQUIRED) Reason reason, @Schema(requiredMode=REQUIRED) String details,
      @Schema(requiredMode=REQUIRED) Instant createdAt, @Schema(requiredMode=REQUIRED) Status status, Resolution resolution,
      String decision, Instant resolvedAt, String resolvedBy, @Schema(requiredMode=REQUIRED) boolean reviewRemoved,
      @Schema(requiredMode=REQUIRED) List<EvidenceView> evidence) {}
    public record ReportPage(@Schema(requiredMode=REQUIRED) List<ReportView> items,@Schema(requiredMode=REQUIRED) long total,@Schema(requiredMode=REQUIRED) long pendingCount,@Schema(requiredMode=REQUIRED) long resolvedCount,@Schema(requiredMode=REQUIRED) int page,@Schema(requiredMode=REQUIRED) int size,@Schema(requiredMode=REQUIRED) boolean hasNext) {}
    public record ReadRequest(List<String> messageIds) {}
    public record FollowupRequest(String clientRequestId,String text,List<EvidenceInput> evidence) {}
    public record FollowupView(@Schema(requiredMode=REQUIRED) String id,@Schema(requiredMode=REQUIRED) String text,@Schema(requiredMode=REQUIRED) Instant createdAt,@Schema(requiredMode=REQUIRED) List<EvidenceView> evidence) {}
    public record FollowupPage(@Schema(requiredMode=REQUIRED) List<FollowupView> items,@Schema(requiredMode=REQUIRED) long total,@Schema(requiredMode=REQUIRED) boolean hasNext,@Schema(requiredMode=REQUIRED) long evidenceCount) {}
    public record Person(@Schema(requiredMode=REQUIRED) String id, @Schema(requiredMode=REQUIRED) String name,
      @Schema(requiredMode=REQUIRED) String role, @Schema(requiredMode=REQUIRED) boolean suspended) {}
    public record NoticeView(@Schema(requiredMode=REQUIRED) String id, @Schema(requiredMode=REQUIRED) String userId,
      @Schema(requiredMode=REQUIRED) String text, @Schema(requiredMode=REQUIRED) Instant createdAt,
      @Schema(requiredMode=REQUIRED) String emailStatus, @Schema(requiredMode=REQUIRED) int attempts, String reviewId, String senderUserId, Instant readAt) {}
    public record AccountView(@Schema(requiredMode=REQUIRED) boolean suspended, @Schema(requiredMode=REQUIRED) List<NoticeView> notices) {}
    public record Activity(@Schema(requiredMode=REQUIRED) String id, @Schema(requiredMode=REQUIRED) String kind,
      @Schema(requiredMode=REQUIRED) Instant at, @Schema(requiredMode=REQUIRED) String title, @Schema(requiredMode=REQUIRED) String details) {}
    public record History(@Schema(requiredMode=REQUIRED) Person person, @Schema(requiredMode=REQUIRED) String role,
      @Schema(requiredMode=REQUIRED) boolean suspended, @Schema(requiredMode=REQUIRED) long bookingCount,
      @Schema(requiredMode=REQUIRED) List<Activity> activities, @Schema(requiredMode=REQUIRED) List<String> limitations) {}
}
