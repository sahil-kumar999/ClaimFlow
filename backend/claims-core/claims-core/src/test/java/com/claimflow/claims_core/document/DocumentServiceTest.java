package com.claimflow.claims_core.document;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.claimflow.claims_core.claim.Claim;
import com.claimflow.claims_core.claim.ClaimRepository;
import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.common.ClaimFlowProperties;
import com.claimflow.claims_core.domain.DocType;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.domain.SettlementMode;
import com.claimflow.claims_core.security.CurrentUserService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock private ClaimDocumentRepository documentRepository;
    @Mock private ClaimRepository claimRepository;
    @Mock private CurrentUserService currentUserService;

    @TempDir Path tempDir;

    private ClaimFlowProperties properties;
    private DocumentService service;
    private AppUser actor;
    private Claim claim;

    @BeforeEach
    void setUp() {
        properties = new ClaimFlowProperties();
        properties.getStorage().setDocuments(tempDir.toString());
        properties.getDocuments().setMaxFileSize(DataSize.ofKilobytes(64));
        DocumentContentValidator validator = new DocumentContentValidator(properties);
        service = new DocumentService(documentRepository, claimRepository, currentUserService, properties, validator);

        actor = new AppUser();
        actor.setId(1L);
        actor.setCompanyId(1L);
        actor.setRole(Role.ADMIN);

        claim = new Claim();
        claim.setId(10L);
        claim.setCompanyId(1L);
        claim.setSettlementMode(SettlementMode.REIMBURSEMENT);

        when(currentUserService.requireCompany(1L)).thenReturn(actor);
        when(claimRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(claim));
    }

    private static byte[] pdfBytes() {
        return ("%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF\n")
                .getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    void validUploadStoresActualContentAndDetectedType() throws Exception {
        byte[] bytes = pdfBytes();
        when(documentRepository.save(any(ClaimDocument.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ClaimDocument saved = service.upload(1L, 10L, DocType.GARAGE_BILL,
                new MockMultipartFile("file", "repair bill.PDF", "text/plain", bytes));

        assertEquals(DocumentContentValidator.PDF, saved.getDetectedType());
        assertEquals(bytes.length, saved.getByteSize());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getClaimId());
        assertEquals(1L, saved.getUploadedBy());
        Path stored = tempDir.resolve("1").resolve("10").resolve(saved.getStorageKey());
        assertArrayEquals(bytes, Files.readAllBytes(stored));
    }

    @Test
    void spoofedFileIsRejectedBeforeAnyDiskWriteOrDbSave() {
        var file = new MockMultipartFile("file", "bill.pdf", "application/pdf",
                "not really a pdf".getBytes(StandardCharsets.UTF_8));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.upload(1L, 10L, DocType.GARAGE_BILL, file));

        assertEquals("VALIDATION", ex.getCode());
        verify(documentRepository, never()).save(any());
        assertEquals(false, Files.exists(tempDir.resolve("1").resolve("10")));
    }

    @Test
    @SuppressWarnings("unchecked")
    void requirementsDependOnClaimSettlementType() {
        ClaimDocument photo = new ClaimDocument();
        photo.setDocType(DocType.DAMAGE_PHOTO);
        when(documentRepository.findByClaimIdOrderByUploadedAtAsc(10L)).thenReturn(List.of(photo));

        Map<String, Object> reimbursement = service.requirements(1L, 10L);
        assertEquals("REIMBURSEMENT", reimbursement.get("claimType"));
        assertEquals(List.of(DocType.DRIVING_LICENCE, DocType.REGISTRATION_CERTIFICATE, DocType.GARAGE_BILL),
                reimbursement.get("missing"));
        assertEquals(65536L, reimbursement.get("maxFileSizeBytes"));

        claim.setSettlementMode(SettlementMode.CASHLESS);
        Map<String, Object> cashless = service.requirements(1L, 10L);
        assertEquals("CASHLESS", cashless.get("claimType"));
        assertEquals(List.of(DocType.DRIVING_LICENCE, DocType.REGISTRATION_CERTIFICATE),
                cashless.get("missing"));
    }
}
