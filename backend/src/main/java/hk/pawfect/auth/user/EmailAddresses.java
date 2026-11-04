package hk.pawfect.auth.user;

import hk.pawfect.auth.AuthException;
import org.springframework.http.HttpStatus;

import java.util.Locale;
import java.util.regex.Pattern;

/** One canonical form for email addresses, so "Mei@Example.com " and "mei@example.com" are the same account. */
public final class EmailAddresses {

    private static final int MAX_LENGTH = 254;
    /** Pragmatic check: one @, no spaces, a dot in the domain. Delivery is what truly proves an address. */
    private static final Pattern SHAPE = Pattern.compile("^[^\\s@]{1,64}@[^\\s@]+\\.[^\\s@]{2,}$");

    private EmailAddresses() {
    }

    public static String normalize(String raw) {
        String email = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (email.isEmpty() || email.length() > MAX_LENGTH || !SHAPE.matcher(email).matches()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "INVALID_EMAIL", "Enter a valid email address.");
        }
        return email;
    }

    /** A friendly default name from the part before the @, e.g. "mei.chan@x.hk" becomes "Mei Chan". */
    public static String nameFrom(String email) {
        String local = email.substring(0, email.indexOf('@')).replaceAll("[._+-]+", " ").trim();
        if (local.isEmpty()) return "Pawfect user";
        StringBuilder name = new StringBuilder();
        for (String word : local.split(" ")) {
            if (word.isEmpty()) continue;
            if (!name.isEmpty()) name.append(' ');
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return name.toString();
    }
}
