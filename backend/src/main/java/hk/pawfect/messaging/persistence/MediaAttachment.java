package hk.pawfect.messaging.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// One file attached to a photo or video message. Stored in its own table.
// The link to its message is a foreign-key column "message_id" that the message's attachment list manages.
@Entity
@Table(name = "media_attachments")
public class MediaAttachment {

    @Id
    private String attachmentId;

    // Where the file is stored. No cloud storage yet, so for now this is just a string given by the caller.
    @Column(nullable = false, length = 500)
    private String fileUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MediaType fileType;

    @Column(nullable = false)
    private int fileSizeKb;

    @Column(nullable = false)
    private Instant uploadedAt;

    // The UML has uploadedBy : AbstractUser. Users are not entities here, so we keep the user id.
    @Column(nullable = false)
    private String uploadedBy;

    protected MediaAttachment() {
    }

    public MediaAttachment(String attachmentId, String fileUrl, MediaType fileType, int fileSizeKb,
                           Instant uploadedAt, String uploadedBy) {
        if (fileUrl == null || fileUrl.isBlank()) {
            throw new IllegalArgumentException("Choose a file first.");
        }
        if (fileType == null) {
            throw new IllegalArgumentException("The file type is required.");
        }
        if (fileSizeKb <= 0) {
            throw new IllegalArgumentException("The file is empty.");
        }
        this.attachmentId = attachmentId;
        this.fileUrl = fileUrl.trim();
        this.fileType = fileType;
        this.fileSizeKb = fileSizeKb;
        this.uploadedAt = uploadedAt;
        this.uploadedBy = uploadedBy;
    }

    // The UML's getURL().
    public String getUrl() {
        return fileUrl;
    }

    public String getAttachmentId() {
        return attachmentId;
    }

    public MediaType getFileType() {
        return fileType;
    }

    public int getFileSizeKb() {
        return fileSizeKb;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }

    public String getUploadedBy() {
        return uploadedBy;
    }
}