package hk.pawfect.booking.persistence;

import hk.pawfect.booking.Booking;
import hk.pawfect.payment.Transaction;
import hk.pawfect.shared.Money;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BookingMapper {

    public BookingEntity toEntity(Booking b) {
        BookingEntity e = new BookingEntity();
        e.setId(b.id());
        e.setOwnerId(b.ownerId());
        e.setSitterId(b.sitterId());
        e.setPets(b.pets());
        e.setStartDate(b.startDate());
        e.setEndDate(b.endDate());
        e.setNightlyRateMinor(b.nightlyRate().amountMinor());
        e.setSubtotalMinor(b.subtotal().amountMinor());
        e.setServiceFeeMinor(b.serviceFee().amountMinor());
        e.setSentAt(b.sentAt());
        e.setReplyDeadline(b.replyDeadline());
        e.setStatus(b.status());
        e.setConfirmedAt(b.confirmedAt());
        e.setPaymentDeadline(b.paymentDeadline());
        e.setDeclineReason(b.declineReason());
        e.setCancellationReason(b.cancellationReason());
        e.setCheckedInAt(b.checkedInAt());
        e.setCompletedAt(b.completedAt());
        e.setCompletedAutomatically(b.completedAutomatically());
        e.setReviewLeft(b.reviewLeft());
        e.setTransactions(b.transactions().stream().map(this::toEmbeddable).toList());
        return e;
    }

    public Booking toDomain(BookingEntity e) {
        List<Transaction> transactions = e.getTransactions().stream().map(this::toTransaction).toList();
        return Booking.reconstitute(e.getId(), e.getOwnerId(), e.getSitterId(), e.getPets(), e.getStartDate(),
                e.getEndDate(), Money.hkd(e.getNightlyRateMinor()), Money.hkd(e.getSubtotalMinor()),
                Money.hkd(e.getServiceFeeMinor()), e.getSentAt(), e.getReplyDeadline(), e.getStatus(),
                e.getConfirmedAt(), e.getPaymentDeadline(), e.getDeclineReason(), e.getCancellationReason(),
                e.getCheckedInAt(), e.getCompletedAt(), e.isCompletedAutomatically(), e.isReviewLeft(), transactions);
    }

    private TransactionEmbeddable toEmbeddable(Transaction t) {
        return new TransactionEmbeddable(t.id(), t.kind(), t.method(), t.amount().amountMinor(), t.createdAt(),
                t.updatedAt(), t.status(), t.failureReason());
    }

    private Transaction toTransaction(TransactionEmbeddable t) {
        return Transaction.reconstitute(t.id(), t.kind(), t.method(), Money.hkd(t.amountMinor()), t.createdAt(),
                t.updatedAt(), t.status(), t.failureReason());
    }
}
