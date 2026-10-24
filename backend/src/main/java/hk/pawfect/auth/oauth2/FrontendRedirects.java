package hk.pawfect.auth.oauth2;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Builds the URL the browser returns to after Google sign-in. Values go in the URL fragment (after #), which
 * browsers never send to any server, so the token doesn't end up in access logs or Referer headers.
 * The base URL is fixed by configuration, never taken from the request, so it can't be turned into an open redirect.
 */
final class FrontendRedirects {

    private FrontendRedirects() {
    }

    static String withFragment(String callbackUrl, Map<String, String> values) {
        int hash = callbackUrl.indexOf('#');
        String base = hash >= 0 ? callbackUrl.substring(0, hash) : callbackUrl;
        StringJoiner fragment = new StringJoiner("&");
        values.forEach((k, v) -> fragment.add(URLEncoder.encode(k, StandardCharsets.UTF_8) + "=" + URLEncoder.encode(v, StandardCharsets.UTF_8)));
        return base + "#" + fragment;
    }

    static String error(String callbackUrl, String code) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("error", code);
        return withFragment(callbackUrl, values);
    }
}
