package hk.pawfect.verification.persistence;

import hk.pawfect.verification.DocumentKind;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.util.Arrays;
import java.util.Objects;

@Embeddable
public class VerificationDocumentEmbeddable {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DocumentKind kind;

    @Column(nullable = false)
    private String fileName;

    @Column(nullable = false)
    private String mediaType;

    /** bytea is what Postgres stores, and what H2 accepts in PostgreSQL mode. */
    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] content;

    protected VerificationDocumentEmbeddable() {
    }

    public VerificationDocumentEmbeddable(DocumentKind kind, String fileName, String mediaType, byte[] content) {
        this.kind = kind;
        this.fileName = fileName;
        this.mediaType = mediaType;
        this.content = content;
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
        return content;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof VerificationDocumentEmbeddable document)) return false;
        return kind == document.kind && Objects.equals(fileName, document.fileName)
                && Objects.equals(mediaType, document.mediaType) && Arrays.equals(content, document.content);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, fileName, mediaType, Arrays.hashCode(content));
    }
}
