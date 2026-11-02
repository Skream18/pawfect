package hk.pawfect.review.notification;
import hk.pawfect.review.persistence.ReportEntity;
import hk.pawfect.review.persistence.ReviewEntity;


/** Recipient-specific wording shared by the inbox and email outbox. */
public final class NotificationText {
    private NotificationText() {}
    public static String allegation(ReportEntity report) {
        String category = report.reason.toLowerCase(java.util.Locale.ROOT).replace('_',' ');
        return "A " + category + " concern has been raised about " + (report.reviewId==null ? "your account or service" : "your review")
            + ". An allegation is not a finding of wrongdoing. The reporter's identity and private evidence are confidential.";
    }
    public static String submitted(ReportEntity report,String userId,String name) {
        boolean reporter=userId.equals(report.reporterId);
        return "Dear " + name + ",\n\n" + (reporter
            ? "Thank you for contacting Pawfect. Your report has been received and is awaiting investigation by our moderation team. No decision has been made yet."
            : "We are writing to let you know that a report involving your account or review has been received. " + allegation(report))
            + "\n\nReport reference: " + report.id + "\nCategory: " + report.reason.toLowerCase(java.util.Locale.ROOT).replace('_',' ')
            + "\n\nYou can follow this investigation in My reports"
            + ". We will notify you here and by email when a decision is recorded. Email delivery depends on an available account email address."
            + "\n\nIf you need to follow up, contact Pawfect support and include the report reference above. This is an automated update; replies to this conversation are unavailable."
            + "\n\nWarm regards,\nThe Pawfect Team\nPet care, with peace of mind.";
    }
    public static String format(ReportEntity report, String userId, String name) {
        boolean reporter = userId.equals(report.reporterId);
        String outcome = switch (report.resolution) {
            case "DISMISS" -> "The report has been dismissed. No moderation action was taken as part of this decision.";
            case "WARN" -> reporter ? "A formal warning has been issued to the reported account." : "A formal warning has been issued to your account. Please follow Pawfect's community and service standards in future interactions.";
            case "SUSPEND" -> reporter ? "The reported account has been suspended." : "Your Pawfect account has been suspended. Access to account features is restricted.";
            case "REMOVE_REVIEW" -> reporter ? "The reported review has been removed from public display." : "Your reported review has been removed from public display. Its audit record is retained and a replacement review cannot be submitted for the same booking.";
            default -> "The investigation is complete.";
        };
        if (report.reviewRemoved && !"REMOVE_REVIEW".equals(report.resolution))
            outcome += reporter ? " The reported review has also been removed from public display." : " Your reported review has also been removed from public display. Its audit record is retained and a replacement review cannot be submitted for the same booking.";
        String category = switch (report.reason) {
            case "SERVICE_DISPUTE" -> "Service dispute";
            case "SAFETY_VIOLATION" -> "Safety violation";
            case "CONTENT_VIOLATION" -> "Content violation";
            default -> "Account or review report";
        };
        return "Dear " + name + ",\n\n"
            + (reporter ? "Thank you for bringing your concern to Pawfect. Our moderation team has completed the investigation of your report." : "Our moderation team has completed an investigation involving your account or review. Please read the decision below carefully.")
            + "\n\nReport reference: " + report.id + "\nCategory: " + category
            + "\n\nInvestigation outcome\n" + outcome
            + "\n\nModerator's explanation\n" + report.decision
            + "\n\n" + (reporter ? "You can review the outcome and your submitted evidence in My reports. If you need to follow up, contact Pawfect support and include the report reference above." : "If you believe this decision is incorrect, contact Pawfect support to request a review and include the report reference above.")
            + "\n\nThis is an automated update. Replies to this conversation are unavailable."
            + "\nWarm regards,\nThe Pawfect Team\nPet care, with peace of mind.";
    }
    public static String review(String sitter,String owner,ReviewEntity review) {
        return "Automatic review update\n\nHello " + sitter + ",\n\n" + owner
            + " has submitted a review of your completed stay.\n\nRating: " + review.rating + " out of 5 stars"
            + "\nBooking reference: " + review.bookingId
            + (review.comment==null || review.comment.isBlank() ? "\nNo written comment was provided." : "\n\nReview comment\n" + review.comment)
            + "\n\nYou can view this review on your sitter profile. Your public average is shown once you have at least three visible reviews."
            + "\n\nReview by " + owner + ". This update was sent automatically by Pawfect when the review was submitted.";
    }
}
