package hk.pawfect.messaging.notification.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, String> {

    // A user's notifications, newest first.
    List<Notification> findByRecipientIdOrderBySentAtDesc(String recipientId);
}