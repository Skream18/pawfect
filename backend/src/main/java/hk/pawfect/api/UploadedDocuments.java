package hk.pawfect.api;

import hk.pawfect.verification.DocumentKind;
import hk.pawfect.verification.VerificationApplication;
import hk.pawfect.verification.VerificationDocument;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

final class UploadedDocuments {

    private UploadedDocuments() {
    }

    static VerificationDocument required(DocumentKind kind, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(VerificationApplication.BOTH_DOCUMENTS);
        }
        return read(kind, file);
    }

    static List<VerificationDocument> replacements(MultipartFile governmentId, MultipartFile proofOfAddress) {
        List<VerificationDocument> documents = new ArrayList<>();
        if (governmentId != null && !governmentId.isEmpty()) {
            documents.add(read(DocumentKind.GOVERNMENT_ID, governmentId));
        }
        if (proofOfAddress != null && !proofOfAddress.isEmpty()) {
            documents.add(read(DocumentKind.PROOF_OF_ADDRESS, proofOfAddress));
        }
        return documents;
    }

    private static VerificationDocument read(DocumentKind kind, MultipartFile file) {
        try {
            return VerificationDocument.of(kind, file.getOriginalFilename(), file.getContentType(), file.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the uploaded file", e);
        }
    }
}
