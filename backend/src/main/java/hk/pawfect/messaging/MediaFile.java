package hk.pawfect.messaging;

// One file the sender wants to attach: where it is and how big it is (in KB).
// There is no upload yet, so the location is just a string given by the caller.
public record MediaFile(String fileUrl, int fileSizeKb) {
}