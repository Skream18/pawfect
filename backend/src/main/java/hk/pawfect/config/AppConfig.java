package hk.pawfect.config;

import hk.pawfect.shared.HongKong;
import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

@Configuration
public class AppConfig {

    static {
        // Every Java enum becomes a named schema, so the generated TypeScript gets one type per status.
        ModelResolver.enumsAsRef = true;
    }

    @Bean
    DemoClock clock() {
        return new DemoClock(Clock.system(HongKong.ZONE));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    OpenAPI pawfectOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Pawfect API")
                .version("0.1.0")
                .description("Statuses and allowed actions are defined here; the frontend's types are generated from this spec."));
    }
}
