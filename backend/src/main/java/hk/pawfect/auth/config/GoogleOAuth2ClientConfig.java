package hk.pawfect.auth.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

/**
 * Registers Google as the only OAuth2 sign-in provider, but only once a client id and secret are configured.
 * Without them the app (and its tests) start normally and the Google endpoints simply aren't there.
 */
@Configuration
@ConditionalOnExpression("!'${pawfect.auth.google.client-id:}'.isBlank() and !'${pawfect.auth.google.client-secret:}'.isBlank()")
public class GoogleOAuth2ClientConfig {

    public static final String REGISTRATION_ID = "google";

    @Bean
    ClientRegistrationRepository pawfectClientRegistrationRepository(AuthProperties properties) {
        AuthProperties.Google google = properties.google();
        ClientRegistration registration = CommonOAuth2Provider.GOOGLE.getBuilder(REGISTRATION_ID)
                .clientId(google.clientId())
                .clientSecret(google.clientSecret())
                .redirectUri(google.redirectUri())
                .scope("openid", "profile", "email")
                .build();
        return new InMemoryClientRegistrationRepository(registration);
    }
}
