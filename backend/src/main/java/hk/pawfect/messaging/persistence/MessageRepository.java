package hk.pawfect.messaging.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, String> {

    List<Message> findByBookingIdOrderBySentAtAsc(String bookingId);
}