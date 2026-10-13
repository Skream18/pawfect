package hk.pawfect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class BackendApplication {

    public static void main(String[] args) {
        // Hikari pings any connection idle for over 0.5 s before handing it out: one extra round trip to the
        // remote database on almost every request. The pool's keepalive (application.yml) covers dead connections.
        System.setProperty("com.zaxxer.hikari.aliveBypassWindowMs", "30000");
        SpringApplication.run(BackendApplication.class, args);
    }
}
