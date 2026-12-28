package com.claimflow.claims_core.document;

import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.common.ClaimFlowProperties;
import com.claimflow.claims_core.domain.DocType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Validates uploaded claim documents by inspecting actual file bytes (magic numbers),
 * never trusting the client-supplied Content-Type or filename extension alone.
 */
@Component
public class DocumentContentValidator {

    public static final String JPEG = "image/jpeg";
    public static final String PNG = "image/png";
    public static final String PDF = "application/pdf";

    private static final Map<String, String> EXTENSION_TO_MIME = Map.of(
            ".jpg", JPEG, ".jpeg", JPEG, ".png", PNG, ".pdf", PDF);

    private static final Map<String, String> MIME_LABEL = Map.of(
            JPEG, "JPG/JPEG", PNG, "PNG", PDF, "PDF");

    private final ClaimFlowProperties properties;

    public DocumentContentValidator(ClaimFlowProperties properties) {
        this.properties = properties;
    }

    public record ValidatedDocument(byte[] bytes, String detectedType, long maxFileSize) {
    }

    /** Returns the detected MIME type of a valid file. */
    public String validate(DocType docType, MultipartFile file) throws IOException {
        return validateAndRead(docType, file).detectedType();
    }

    /**
     * Reads and validates the uploaded bytes before anything is written to disk or the DB.
     * Throws ApiException when the file is empty, too large, unsupported, or its actual
     * content does not match its extension / document type.
     */
    public ValidatedDocument validateAndRead(DocType docType, MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw ApiException.validation("File is required.");
        }
        long maxBytes = properties.getDocuments().getMaxFileSize().toBytes();
        if (file.getSize() > maxBytes) {
            throw tooLarge(maxBytes);
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = extension(original);
        String declaredMime = EXTENSION_TO_MIME.get(ext);
        if (declaredMime == null) {
            throw ApiException.validation("Unsupported file type '" + ext
                    + "'. Allowed formats: JPG, JPEG, PNG, PDF.");
        }

        byte[] bytes = file.getBytes();
        if (bytes.length > maxBytes) {
            throw tooLarge(maxBytes);
        }
        String detected = detect(bytes);
        if (detected == null) {
            throw ApiException.validation("File content is not a valid JPG, PNG or PDF file. "
                    + "File type is verified from content, not just the extension.");
        }
        if (!detected.equals(declaredMime)) {
            throw ApiException.validation("File content (" + MIME_LABEL.get(detected)
                    + ") does not match filename extension " + ext + ".");
        }
        if (docType == DocType.DAMAGE_PHOTO && !detected.startsWith("image/")) {
            throw ApiException.validation("Damage photo must be a JPG or PNG image, not a PDF.");
        }
        return new ValidatedDocument(bytes, detected, maxBytes);
    }

    /** Sniffs magic bytes to identify JPEG, PNG or PDF; returns null for anything else. */
    public static String detect(byte[] bytes) {
        if (bytes == null || bytes.length < 8) return null;
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return JPEG;
        }
        byte[] pngSignature = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        for (int i = 0; i < pngSignature.length; i++) {
            if (bytes[i] != pngSignature[i]) {
                return isPdf(bytes) ? PDF : null;
            }
        }
        return PNG;
    }

    public static boolean isPdf(byte[] bytes) {
        if (bytes == null || bytes.length < 8) return false;
        byte[] header = "%PDF-".getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < header.length; i++) {
            if (bytes[i] != header[i]) return false;
        }
        int from = Math.max(header.length, bytes.length - 2048);
        String tail = new String(bytes, from, bytes.length - from, StandardCharsets.ISO_8859_1);
        return tail.contains("%%EOF");
    }

    public static Set<String> allowedMimeTypes() {
        return Set.of(JPEG, PNG, PDF);
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot).toLowerCase(Locale.ROOT);
    }

    private static ApiException tooLarge(long maxBytes) {
        return ApiException.of(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE",
                "File exceeds the maximum allowed size of " + (maxBytes / (1024 * 1024)) + " MB.");
    }
}
