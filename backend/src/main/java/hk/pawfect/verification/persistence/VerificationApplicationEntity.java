package hk.pawfect.verification.persistence;

import hk.pawfect.verification.VerificationStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "verification_applications")
public class VerificationApplicationEntity {

    @Id
    private String id;

    @Column(nullable = false)
    private String sitterId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VerificationStatus status;

    @Column(nullable = false)
    private Instant submittedAt;

    private String claimedBy;

    @Column(length = 2000)
    private String revisionNote;

    private LocalDate revisionDeadline;

    @Column(length = 2000)
    private String rejectionReason;

    private LocalDate reapplyAfter;

    private Instant decidedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "verification_documents", joinColumns = @JoinColumn(name = "application_id"))
    @OrderColumn(name = "document_order")
    private List<VerificationDocumentEmbeddable> documents = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "verification_background_checks", joinColumns = @JoinColumn(name = "application_id"))
    @OrderColumn(name = "check_order")
    private List<BackgroundCheckEmbeddable> backgroundChecks = new ArrayList<>();

    protected VerificationApplicationEntity() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSitterId() {
        return sitterId;
    }

    public void setSitterId(String sitterId) {
        this.sitterId = sitterId;
    }

    public VerificationStatus getStatus() {
        return status;
    }

    public void setStatus(VerificationStatus status) {
        this.status = status;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public String getClaimedBy() {
        return claimedBy;
    }

    public void setClaimedBy(String claimedBy) {
        this.claimedBy = claimedBy;
    }

    public String getRevisionNote() {
        return revisionNote;
    }

    public void setRevisionNote(String revisionNote) {
        this.revisionNote = revisionNote;
    }

    public LocalDate getRevisionDeadline() {
        return revisionDeadline;
    }

    public void setRevisionDeadline(LocalDate revisionDeadline) {
        this.revisionDeadline = revisionDeadline;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public LocalDate getReapplyAfter() {
        return reapplyAfter;
    }

    public void setReapplyAfter(LocalDate reapplyAfter) {
        this.reapplyAfter = reapplyAfter;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(Instant decidedAt) {
        this.decidedAt = decidedAt;
    }

    public List<VerificationDocumentEmbeddable> getDocuments() {
        return documents;
    }

    public void setDocuments(List<VerificationDocumentEmbeddable> documents) {
        this.documents = documents;
    }

    public List<BackgroundCheckEmbeddable> getBackgroundChecks() {
        return backgroundChecks;
    }

    public void setBackgroundChecks(List<BackgroundCheckEmbeddable> backgroundChecks) {
        this.backgroundChecks = backgroundChecks;
    }
}
