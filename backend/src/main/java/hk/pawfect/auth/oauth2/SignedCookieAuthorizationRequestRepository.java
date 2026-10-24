package hk.pawfect.auth.oauth2;

import hk.pawfect.auth.AuthTime;
import hk.pawfect.auth.config.AuthKeys;
import hk.pawfect.auth.config.AuthProperties;
import hk.pawfect.shared.Role;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;

import javax.crypto.SecretKey;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Keeps the in-flight Google authorization request in a short-lived, HMAC-signed, HttpOnly cookie instead of an
 * HTTP session, so the server stays stateless and any instance can finish the login.
 *
 * <p>The cookie holds plain strings (no Java serialization), and its signature is checked before anything in it
 * is used. It also carries the role chosen on the sign-up screen ({@code ?role=OWNER|SITTER} on the authorize
 * URL), which the success handler reads from the request attribute {@link #REQUESTED_ROLE_ATTRIBUTE}.
 */
public class SignedCookieAuthorizationRequestRepository implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

    public static final String COOKIE_NAME = "pawfect_oauth2";
    public static final String COOKIE_PATH = "/api/auth/oauth2";
    public static final String ROLE_PARAMETER = "role";
    public static final String REQUESTED_ROLE_ATTRIBUTE = SignedCookieAuthorizationRequestRepository.class.getName() + ".ROLE";

    private static final String EXPIRES = "exp";
    private static final String ROLE = "role";
    private static final String AUTHORIZATION_URI = "authorizationUri";
    private static final String CLIENT_ID = "clientId";
    private static final String REDIRECT_URI = "redirectUri";
    private static final String SCOPES = "scopes";
    private static final String STATE = "state";
    private static final String REQUEST_URI = "authorizationRequestUri";
    private static final String PARAMETER_PREFIX = "p.";
    private static final String ATTRIBUTE_PREFIX = "a.";

    private final SecretKey signingKey;
    private final Duration ttl;
    private final boolean secureCookie;
    private final AuthTime time;

    public SignedCookieAuthorizationRequestRepository(AuthKeys keys, AuthProperties properties, AuthTime time) {
        this.signingKey = keys.cookieSigningKey();
        this.ttl = properties.google().stateCookieTtl();
        this.secureCookie = properties.google().cookieSecure();
        this.time = time;
    }

    @Override
    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        Stored stored = read(request);
        if (stored == null) return null;
        String state = request.getParameter(OAuth2ParameterNames.STATE);
        if (state == null || !state.equals(stored.request().getState())) return null;
        return stored.request();
    }

    @Override
    public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorizationRequest, HttpServletRequest request,
                                         HttpServletResponse response) {
        if (authorizationRequest == null) {
            clear(response);
            return;
        }
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put(EXPIRES, Long.toString(time.now().plus(ttl).getEpochSecond()));
        Role role = parseSelfServiceRole(request.getParameter(ROLE_PARAMETER));
        if (role != null) fields.put(ROLE, role.name());
        fields.put(AUTHORIZATION_URI, authorizationRequest.getAuthorizationUri());
        fields.put(CLIENT_ID, authorizationRequest.getClientId());
        fields.put(REDIRECT_URI, authorizationRequest.getRedirectUri());
        fields.put(SCOPES, String.join(" ", authorizationRequest.getScopes()));
        fields.put(STATE, authorizationRequest.getState());
        fields.put(REQUEST_URI, authorizationRequest.getAuthorizationRequestUri());
        authorizationRequest.getAdditionalParameters().forEach((k, v) -> {
            if (v != null) fields.put(PARAMETER_PREFIX + k, v.toString());
        });
        authorizationRequest.getAttributes().forEach((k, v) -> {
            if (v != null) fields.put(ATTRIBUTE_PREFIX + k, v.toString());
        });

        String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(encode(fields).getBytes(StandardCharsets.UTF_8));
        write(response, payload + "." + sign(payload), ttl);
    }

    @Override
    public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request, HttpServletResponse response) {
        Stored stored = read(request);
        clear(response);
        if (stored == null) return null;
        String state = request.getParameter(OAuth2ParameterNames.STATE);
        if (state == null || !state.equals(stored.request().getState())) return null;
        if (stored.role() != null) request.setAttribute(REQUESTED_ROLE_ATTRIBUTE, stored.role());
        return stored.request();
    }

    /** OWNER or SITTER from the query string; anything else (including ADMIN) counts as no choice. */
    static Role parseSelfServiceRole(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "OWNER" -> Role.OWNER;
            case "SITTER" -> Role.SITTER;
            default -> null;
        };
    }

    private Stored read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        String value = Arrays.stream(cookies)
                .filter(c -> COOKIE_NAME.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
        if (value == null) return null;

        int dot = value.lastIndexOf('.');
        if (dot <= 0 || dot == value.length() - 1) return null;
        String payload = value.substring(0, dot);
        byte[] expected = sign(payload).getBytes(StandardCharsets.US_ASCII);
        byte[] actual = value.substring(dot + 1).getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(expected, actual)) return null;

        Map<String, String> fields;
        try {
            fields = decode(new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            return null;
        }
        long expires;
        try {
            expires = Long.parseLong(fields.getOrDefault(EXPIRES, "0"));
        } catch (NumberFormatException e) {
            return null;
        }
        if (time.now().getEpochSecond() >= expires) return null;

        Map<String, Object> parameters = new LinkedHashMap<>();
        Map<String, Object> attributes = new LinkedHashMap<>();
        fields.forEach((k, v) -> {
            if (k.startsWith(PARAMETER_PREFIX)) parameters.put(k.substring(PARAMETER_PREFIX.length()), v);
            if (k.startsWith(ATTRIBUTE_PREFIX)) attributes.put(k.substring(ATTRIBUTE_PREFIX.length()), v);
        });
        Set<String> scopes = new LinkedHashSet<>();
        for (String scope : fields.getOrDefault(SCOPES, "").split(" ")) {
            if (!scope.isBlank()) scopes.add(scope);
        }

        try {
            OAuth2AuthorizationRequest.Builder builder = OAuth2AuthorizationRequest.authorizationCode()
                    .authorizationUri(fields.get(AUTHORIZATION_URI))
                    .clientId(fields.get(CLIENT_ID))
                    .redirectUri(fields.get(REDIRECT_URI))
                    .scopes(scopes)
                    .state(fields.get(STATE))
                    .additionalParameters(parameters)
                    .attributes(attributes);
            if (fields.get(REQUEST_URI) != null) builder.authorizationRequestUri(fields.get(REQUEST_URI));
            return new Stored(builder.build(), parseSelfServiceRole(fields.get(ROLE)));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void write(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax") // Google's redirect back is a top-level GET, which Lax allows.
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clear(HttpServletResponse response) {
        write(response, "", Duration.ZERO);
    }

    private String sign(String payload) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(AuthKeys.hmac(signingKey, payload.getBytes(StandardCharsets.US_ASCII)));
    }

    private static String encode(Map<String, String> fields) {
        StringJoiner joiner = new StringJoiner("&");
        fields.forEach((k, v) -> {
            if (v != null) joiner.add(URLEncoder.encode(k, StandardCharsets.UTF_8) + "=" + URLEncoder.encode(v, StandardCharsets.UTF_8));
        });
        return joiner.toString();
    }

    private static Map<String, String> decode(String encoded) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (String pair : encoded.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            if (eq <= 0) throw new IllegalArgumentException("malformed cookie field");
            fields.put(URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8),
                    URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
        }
        return fields;
    }

    private record Stored(OAuth2AuthorizationRequest request, Role role) {
    }
}
