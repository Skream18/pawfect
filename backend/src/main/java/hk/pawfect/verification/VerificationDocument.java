package hk.pawfect.verification;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** One uploaded file. The bytes are what the administrator reviews. */
public final class VerificationDocument {

    public static final int MAX_BYTES = 10 * 1024 * 1024;
    public static final String TOO_BIG = "That file is over 10 MB. Upload a smaller scan or photo.";
    public static final String BAD_TYPE = "Upload a PDF, JPG or PNG file.";
    public static final String EMPTY = "The file is empty.";
    public static final String NEEDS_NAME = "A document needs a file name.";

    private static final Set<String> TYPES = Set.of("application/pdf", "image/jpeg", "image/png");

    private final DocumentKind kind;
    private final String fileName;
    private final String mediaType;
    private final byte[] content;

    private VerificationDocument(DocumentKind kind, String fileName, String mediaType, byte[] content) {
        this.kind = Objects.requireNonNull(kind);
        this.fileName = fileName;
        this.mediaType = mediaType;
        this.content = content;
    }

    public static VerificationDocument of(DocumentKind kind, String fileName, String mediaType, byte[] content) {
        if (fileName == null || fileName.isBlank()) throw new IllegalArgumentException(NEEDS_NAME);
        if (content == null || content.length == 0) throw new IllegalArgumentException(EMPTY);
        if (content.length > MAX_BYTES) throw new IllegalArgumentException(TOO_BIG);
        String canonical = canonicalType(fileName, mediaType);
        if (canonical == null) throw new IllegalArgumentException(BAD_TYPE);
        return new VerificationDocument(kind, fileName.trim(), canonical, content.clone());
    }

    /** A row already stored has already passed {@link #of}. */
    public static VerificationDocument reconstitute(DocumentKind kind, String fileName, String mediaType, byte[] content) {
        return new VerificationDocument(kind, fileName, mediaType, content == null ? new byte[0] : content.clone());
    }

    private static String canonicalType(String fileName, String mediaType) {
        String declared = mediaType == null ? "" : mediaType.toLowerCase(Locale.ROOT).split(";", 2)[0].trim();
        if ("image/jpg".equals(declared)) declared = "image/jpeg";
        if (TYPES.contains(declared)) return declared;
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) return "application/pdf";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".png")) return "image/png";
        return null;
    }

    public DocumentKind kind() {
        return kind;
    }

    public String fileName() {
        return fileName;
    }

    public String mediaType() {
        return mediaType;
    }

    public byte[] content() {
        return content.clone();
    }

    public int sizeBytes() {
        return content.length;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof VerificationDocument document)) return false;
        return kind == document.kind && fileName.equals(document.fileName) && mediaType.equals(document.mediaType)
                && Arrays.equals(content, document.content);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, fileName, mediaType, Arrays.hashCode(content));
    }
}
