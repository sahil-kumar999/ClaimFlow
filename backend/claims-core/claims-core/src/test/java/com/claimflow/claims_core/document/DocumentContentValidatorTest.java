package com.claimflow.claims_core.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.common.ClaimFlowProperties;
import com.claimflow.claims_core.domain.DocType;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

class DocumentContentValidatorTest {

    private DocumentContentValidator validator;

    @BeforeEach
    void setUp() {
        ClaimFlowProperties properties = new ClaimFlowProperties();
        properties.getDocuments().setMaxFileSize(DataSize.ofKilobytes(4));
        validator = new DocumentContentValidator(properties);
    }

    private static byte[] jpeg() {
        return new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16,
                'J', 'F', 'I', 'F', 0, 1, 0, 1, 0, 0};
    }

    private static byte[] png() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13};
    }

    private static byte[] pdf() {
        return ("%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF\n")
                .getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    void acceptsValidJpegPngAndPdfRegardlessOfDeclaredContentType() throws Exception {
        assertEquals(DocumentContentValidator.JPEG, validator.validate(DocType.DAMAGE_PHOTO,
                new MockMultipartFile("file", "damage.jpg", "text/plain", jpeg())));
        assertEquals(DocumentContentValidator.PNG, validator.validate(DocType.DRIVING_LICENCE,
                new MockMultipartFile("file", "licence.png", "application/octet-stream", png())));
        assertEquals(DocumentContentValidator.PDF, validator.validate(DocType.GARAGE_BILL,
                new MockMultipartFile("file", "bill.pdf", "text/plain", pdf())));
    }

    @Test
    void rejectsSpoofedPdfContainingPlainText() {
        var file = new MockMultipartFile("file", "fake.pdf", "application/pdf",
                "this is not a pdf".getBytes(StandardCharsets.UTF_8));
        ApiException ex = assertThrows(ApiException.class, () -> validator.validate(DocType.GARAGE_BILL, file));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertTrue(ex.getMessage().contains("File content is not a valid"));
    }

    @Test
    void rejectsPdfWithoutEofMarker() {
        var file = new MockMultipartFile("file", "broken.pdf", "application/pdf",
                "%PDF-1.4\n1 0 obj\n".getBytes(StandardCharsets.ISO_8859_1));
        assertThrows(ApiException.class, () -> validator.validate(DocType.GARAGE_BILL, file));
    }

    @Test
    void rejectsMismatchBetweenContentAndExtension() {
        var file = new MockMultipartFile("file", "photo.pdf", "application/pdf", png());
        ApiException ex = assertThrows(ApiException.class, () -> validator.validate(DocType.GARAGE_BILL, file));
        assertTrue(ex.getMessage().contains("does not match filename extension"));
    }

    @Test
    void rejectsUnsupportedExtensions() {
        for (String name : new String[] {"script.exe", "notes.txt", "noextension"}) {
            var file = new MockMultipartFile("file", name, "application/octet-stream", jpeg());
            ApiException ex = assertThrows(ApiException.class, () -> validator.validate(DocType.GARAGE_BILL, file));
            assertTrue(ex.getMessage().contains("Unsupported file type"));
        }
    }

    @Test
    void rejectsPdfAsDamagePhoto() {
        var file = new MockMultipartFile("file", "damage.pdf", "application/pdf", pdf());
        ApiException ex = assertThrows(ApiException.class, () -> validator.validate(DocType.DAMAGE_PHOTO, file));
        assertTrue(ex.getMessage().contains("Damage photo must be a JPG or PNG image"));
    }

    @Test
    void rejectsOversizedFile() {
        byte[] big = new byte[4097];
        big[0] = (byte) 0xFF; big[1] = (byte) 0xD8; big[2] = (byte) 0xFF;
        var file = new MockMultipartFile("file", "damage.jpg", "image/jpeg", big);
        ApiException ex = assertThrows(ApiException.class, () -> validator.validate(DocType.DAMAGE_PHOTO, file));
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, ex.getStatus());
        assertEquals("FILE_TOO_LARGE", ex.getCode());
    }

    @Test
    void rejectsEmptyFile() {
        var file = new MockMultipartFile("file", "damage.jpg", "image/jpeg", new byte[0]);
        ApiException ex = assertThrows(ApiException.class, () -> validator.validate(DocType.DAMAGE_PHOTO, file));
        assertTrue(ex.getMessage().contains("File is required"));
    }
}
