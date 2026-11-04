package hk.pawfect.messaging.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConversationRepository extends JpaRepository<Conversation, String> {

    Optional<Conversation> findByBookingId(String bookingId);
}