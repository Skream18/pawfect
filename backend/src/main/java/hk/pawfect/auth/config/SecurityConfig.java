package hk.pawfect.auth.config;

import hk.pawfect.auth.AuthTime;
import hk.pawfect.auth.command.Invoker;
import hk.pawfect.auth.command.UserController;
import hk.pawfect.auth.jwt.JwtActorBridgeFilter;
import hk.pawfect.auth.jwt.ProblemJsonSecurityHandlers;
import hk.pawfect.auth.oauth2.GoogleLoginFailureHandler;
import hk.pawfect.auth.oauth2.GoogleLoginSuccessHandler;
import hk.pawfect.auth.oauth2.SignedCookieAuthorizationRequestRepository;
import hk.pawfect.auth.oauth2.StatelessAuthorizedClientRepository;
import hk.pawfect.auth.user.UserAccountService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Stateless security: no HTTP session, no CSRF token (nothing is authenticated by cookie), and a Bearer JWT on
 * each request.
 *
 * <p>Compatibility with the existing API: with {@code pawfect.auth.enforce-jwt=false} (the default) every
 * existing endpoint behaves exactly as before, and a valid JWT, when sent, takes over the dev
 * {@code X-Pawfect-Actor} header (see {@link JwtActorBridgeFilter}). Set it to true once the frontend sends
 * tokens, and /api/** then requires one.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String AUTHORIZE_BASE_URI = "/api/auth/oauth2/authorize";
    public static final String CALLBACK_URI_PATTERN = "/api/auth/oauth2/callback/*";

    /** Public sign-in endpoints. A stale token sent to them is ignored instead of failing the request. */
    private static final List<String> PUBLIC_AUTH_PATHS = List.of("/api/auth/otp/", "/api/auth/oauth2/", "/api/auth/providers",
            "/api/auth/login", "/api/auth/register", "/api/auth/password/");

    @Bean
    SecurityFilterChain pawfectSecurityFilterChain(HttpSecurity http,
                                                   AuthProperties properties,
                                                   JwtDecoder jwtDecoder,
                                                   JwtAuthenticationConverter jwtAuthenticationConverter,
                                                   ObjectProvider<ClientRegistrationRepository> clientRegistrations,
                                                   Invoker invoker,
                                                   UserController userController,
                                                   AuthKeys keys,
                                                   AuthTime time,
                                                   UserAccountService users) throws Exception {
        AuthenticationEntryPoint entryPoint = ProblemJsonSecurityHandlers.authenticationEntryPoint();
        AccessDeniedHandler accessDenied = ProblemJsonSecurityHandlers.accessDeniedHandler();

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource(properties)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDenied))
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenResolver(bearerTokenResolver())
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDenied)
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers("/api/auth/me", "/api/auth/token/refresh").authenticated();
                    authorize.requestMatchers("/api/auth/**", "/v3/api-docs/**", "/error").permitAll();
                    if (properties.enforceJwt()) {
                        authorize.requestMatchers("/api/**").authenticated();
                    }
                    authorize.anyRequest().permitAll();
                })
                .addFilterBefore(new JwtActorBridgeFilter(properties.enforceJwt(), users), AuthorizationFilter.class);

        ClientRegistrationRepository registrations = clientRegistrations.getIfAvailable();
        if (registrations != null) {
            http.oauth2Login(oauth2 -> oauth2
                    .clientRegistrationRepository(registrations)
                    // Setting a login page stops Spring generating its own HTML one; this endpoint lists the options.
                    .loginPage("/api/auth/providers")
                    .authorizationEndpoint(endpoint -> endpoint
                            .baseUri(AUTHORIZE_BASE_URI)
                            .authorizationRequestRepository(new SignedCookieAuthorizationRequestRepository(keys, properties, time)))
                    .redirectionEndpoint(endpoint -> endpoint.baseUri(CALLBACK_URI_PATTERN))
                    .authorizedClientRepository(new StatelessAuthorizedClientRepository())
                    .successHandler(new GoogleLoginSuccessHandler(invoker, userController, properties))
                    .failureHandler(new GoogleLoginFailureHandler(properties)));
        }
        return http.build();
    }

    private static BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver standard = new DefaultBearerTokenResolver();
        return (HttpServletRequest request) -> {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            for (String publicPath : PUBLIC_AUTH_PATHS) {
                if (path.startsWith(publicPath)) return null;
            }
            return standard.resolve(request);
        };
    }

    private static CorsConfigurationSource corsConfigurationSource(AuthProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.frontend().allowedOrigins().stream().filter(o -> o != null && !o.isBlank()).toList());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", JwtActorBridgeFilter.ACTOR_HEADER));
        cors.setExposedHeaders(List.of("Retry-After", "WWW-Authenticate"));
        cors.setAllowCredentials(false); // Tokens travel in the Authorization header, never in cookies.
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
