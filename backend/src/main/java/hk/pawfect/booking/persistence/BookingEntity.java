package hk.pawfect.booking.persistence;

import hk.pawfect.booking.BookingStatus;
import hk.pawfect.booking.CancellationReason;
import hk.pawfect.booking.DeclineReason;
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

/** A booking as stored. Mirrors {@link hk.pawfect.booking.Booking} field-for-field; the domain class stays plain. */
@Entity
@Table(name = "bookings")
public class BookingEntity {

    @Id
    private String id;

    @Column(nullable = false)
    private String ownerId;

    @Column(nullable = false)
    private String sitterId;

    @Column(nullable = false)
    private String pets;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    private long nightlyRateMinor;

    @Column(nullable = false)
    private long subtotalMinor;

    @Column(nullable = false)
    private long serviceFeeMinor;

    @Column(nullable = false)
    private Instant sentAt;

    @Column(nullable = false)
    private Instant replyDeadline;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    private Instant confirmedAt;
    private Instant paymentDeadline;

    @Enumerated(EnumType.STRING)
    private DeclineReason declineReason;

    @Enumerated(EnumType.STRING)
    private CancellationReason cancellationReason;

    private Instant checkedInAt;
    private Instant completedAt;

    @Column(nullable = false)
    private boolean completedAutomatically;

    @Column(nullable = false)
    private boolean reviewLeft;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "booking_transactions", joinColumns = @JoinColumn(name = "booking_id"))
    @OrderColumn(name = "transaction_order")
    private List<TransactionEmbeddable> transactions = new ArrayList<>();

    protected BookingEntity() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }

    public String getSitterId() {
        return sitterId;
    }

    public void setSitterId(String sitterId) {
        this.sitterId = sitterId;
    }

    public String getPets() {
        return pets;
    }

    public void setPets(String pets) {
        this.pets = pets;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public long getNightlyRateMinor() {
        return nightlyRateMinor;
    }

    public void setNightlyRateMinor(long nightlyRateMinor) {
        this.nightlyRateMinor = nightlyRateMinor;
    }

    public long getSubtotalMinor() {
        return subtotalMinor;
    }

    public void setSubtotalMinor(long subtotalMinor) {
        this.subtotalMinor = subtotalMinor;
    }

    public long getServiceFeeMinor() {
        return serviceFeeMinor;
    }

    public void setServiceFeeMinor(long serviceFeeMinor) {
        this.serviceFeeMinor = serviceFeeMinor;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public void setSentAt(Instant sentAt) {
        this.sentAt = sentAt;
    }

    public Instant getReplyDeadline() {
        return replyDeadline;
    }

    public void setReplyDeadline(Instant replyDeadline) {
        this.replyDeadline = replyDeadline;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(Instant confirmedAt) {
        this.confirmedAt = confirmedAt;
    }

    public Instant getPaymentDeadline() {
        return paymentDeadline;
    }

    public void setPaymentDeadline(Instant paymentDeadline) {
        this.paymentDeadline = paymentDeadline;
    }

    public DeclineReason getDeclineReason() {
        return declineReason;
    }

    public void setDeclineReason(DeclineReason declineReason) {
        this.declineReason = declineReason;
    }

    public CancellationReason getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(CancellationReason cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public Instant getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(Instant checkedInAt) {
        this.checkedInAt = checkedInAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public boolean isCompletedAutomatically() {
        return completedAutomatically;
    }

    public void setCompletedAutomatically(boolean completedAutomatically) {
        this.completedAutomatically = completedAutomatically;
    }

    public boolean isReviewLeft() {
        return reviewLeft;
    }

    public void setReviewLeft(boolean reviewLeft) {
        this.reviewLeft = reviewLeft;
    }

    public List<TransactionEmbeddable> getTransactions() {
        return transactions;
    }

    public void setTransactions(List<TransactionEmbeddable> transactions) {
        this.transactions = transactions;
    }
}
