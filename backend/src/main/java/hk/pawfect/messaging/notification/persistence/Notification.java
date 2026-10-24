package hk.pawfect.messaging.notification.persistence;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import hk.pawfect.messaging.notification.DeliveryStatus;
import hk.pawfect.messaging.notification.channel.IChannel;
import hk.pawfect.messaging.notification.state.DeliveryStates;
import hk.pawfect.messaging.notification.state.IDeliveryState;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

// The abstract "Notification" of the UML. Subclasses (MessageNotification, later BookingNotification) share one table.
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notifications_recipient", columnList = "recipientId"))
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "notificationType", discriminatorType = DiscriminatorType.STRING)
public abstract class Notification {

    private static final Logger log = LoggerFactory.getLogger(Notification.class);

    @Id
    private String notificationId;

    // The UML has recipient : AbstractUser. Users are not entities here, so we keep the user id.
    @Column(nullable = false)
    private String recipientId;

    @Column(nullable = false)
    private Instant sentAt;

    // Only the status and the retry count are stored. The state object is rebuilt from them (see state()).
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryStatus deliveryStatus;

    // How many retries have been made. The default lets the column be added to a table that already has rows.
    @Column(nullable = false, columnDefinition = "integer default 0")
    private int retryCount;

    // The UML's channels : List<IChannel>.
    @Transient
    private List<IChannel> channels = new ArrayList<>();

    // The current delivery state (State pattern). Not stored: rebuilt from deliveryStatus and retryCount.
    @Transient
    private IDeliveryState state;

    protected Notification() {
    }

    protected Notification(String notificationId, String recipientId, Instant sentAt) {
        this.notificationId = notificationId;
        this.recipientId = recipientId;
        this.sentAt = sentAt;
        this.deliveryStatus = DeliveryStatus.PENDING;
    }

    // Sends the notification through every available channel. If that fails, retries straight away until it is
    // delivered or the retries run out (the rules are in the state classes). Can only be done once.
    // Note: retries run one after another with no waiting. A real system would wait between attempts.
    public void dispatch() {
        IDeliveryState current = state();
        if (current.getStatus() != DeliveryStatus.PENDING) {
            throw new IllegalStateException("Notification " + notificationId + " was already dispatched");
        }
        current = current.transition(sendThroughChannels());
        while (current.canRetry()) {
            current = current.retry().transition(sendThroughChannels());
        }
        applyState(current);
    }

    // One attempt: true if at least one available channel sent it. A channel that throws does not stop the others.
    private boolean sendThroughChannels() {
        boolean delivered = false;
        for (IChannel channel : channels) {
            if (!channel.isAvailable()) {
                continue;
            }
            try {
                channel.send(this);
                delivered = true;
            } catch (RuntimeException e) {
                log.warn("Notification {} could not be sent through {}",
                        notificationId, channel.getClass().getSimpleName(), e);
            }
        }
        return delivered;
    }

    private IDeliveryState state() {
        if (state == null) {
            state = DeliveryStates.of(deliveryStatus, retryCount);
        }
        return state;
    }

    private void applyState(IDeliveryState next) {
        this.state = next;
        this.deliveryStatus = next.getStatus();
        this.retryCount = next.getRetryCount();
    }

    public void setChannels(List<IChannel> channels) {
        this.channels = new ArrayList<>(channels);
    }

    public DeliveryStatus getDeliveryStatus() {
        return deliveryStatus;
    }

    // Forces a status. Normal delivery goes through dispatch(); this follows the UML's updateDeliveryStatus.
    public void updateDeliveryStatus(DeliveryStatus status) {
        applyState(DeliveryStates.of(status, retryCount));
    }

    public int getRetryCount() {
        return retryCount;
    }

    public String getNotificationId() {
        return notificationId;
    }

    public String getRecipientId() {
        return recipientId;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}