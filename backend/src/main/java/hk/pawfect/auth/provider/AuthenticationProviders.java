package hk.pawfect.auth.provider;

import hk.pawfect.auth.AuthException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every {@link AuthenticationService} in the application, by provider name. Spring finds them automatically, so a new
 * provider class is picked up without changing this class or the UserController (Open-Closed Principle).
 */
@Component
public class AuthenticationProviders {

    private final Map<String, AuthenticationService> byName = new LinkedHashMap<>();

    public AuthenticationProviders(List<AuthenticationService> services) {
        for (AuthenticationService service : services) {
            if (byName.put(service.getProviderName(), service) != null) {
                throw new IllegalStateException("Two sign-in providers are named " + service.getProviderName());
            }
        }
    }

    /** The provider with this name; fails with PROVIDER_NOT_SUPPORTED if there is none. */
    public AuthenticationService get(String providerName) {
        AuthenticationService service = byName.get(providerName);
        if (service == null) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "PROVIDER_NOT_SUPPORTED", "This sign-in method isn't available.");
        }
        return service;
    }

    public Set<String> names() {
        return Collections.unmodifiableSet(byName.keySet());
    }
}
