package hk.pawfect.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Passwords are stored only as BCrypt hashes (salted, deliberately slow), never in readable form. */
@Configuration
public class PasswordConfig {

    @Bean
    PasswordEncoder pawfectPasswordEncoder(AuthProperties properties) {
        int strength = properties.password().bcryptStrength();
        if (strength < 10 || strength > 16) {
            throw new IllegalStateException("pawfect.auth.password.bcrypt-strength must be between 10 and 16; got " + strength);
        }
        return new BCryptPasswordEncoder(strength);
    }
}
