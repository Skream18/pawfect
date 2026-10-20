package hk.pawfect.messaging.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Database access for chat messages. This is only an interface: Spring Data writes the implementation at start-up.
 * JpaRepository already gives us save(...), findById(...), findAll(), delete(...) and so on.
 */
public interface ChatMessageRepository extends JpaRepository<ChatMessage, String> {

    // Spring Data builds the SQL from the method name:
    // "findBy BookingId OrderBy SentAt Asc" = select * from chat_messages where booking_id = ? order by sent_at asc.
    // Oldest first, which is the order a chat is displayed in (report 3.4.4, "chronological order").
    List<ChatMessage> findByBookingIdOrderBySentAtAsc(String bookingId);
}