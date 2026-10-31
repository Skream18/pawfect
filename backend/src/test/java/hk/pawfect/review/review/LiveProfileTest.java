package hk.pawfect.review.review;
import hk.pawfect.config.DemoData;
import hk.pawfect.booking.BookingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.DirtiesContext;
import static org.assertj.core.api.Assertions.*;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:live-profile;MODE=PostgreSQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","pawfect.mail.worker-enabled=false"})
@ActiveProfiles("live")
@DirtiesContext
class LiveProfileTest {
    @Autowired ApplicationContext context;
    @Autowired BookingRepository bookings;
    @Test void liveStartupNeverCreatesDemoBookings() {
        assertThat(context.getBeansOfType(DemoData.class)).isEmpty();
        assertThat(bookings.findAll()).isEmpty();
    }
}
