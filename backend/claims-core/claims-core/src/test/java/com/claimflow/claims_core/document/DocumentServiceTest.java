
package com.claimflow.claims_core.document;

import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.claim.Claim;
import com.claimflow.claims_core.claim.ClaimRepository;
import com.claimflow.claims_core.common.ClaimFlowProperties;
import com.claimflow.claims_core.domain.DocType;
import com.claimflow.claims_core.security.CurrentUserService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DocumentServiceTest {

    private ClaimDocumentRepository documentRepository;
    private ClaimRepository claimRepository;
    private CurrentUserService currentUserService;
    private DocumentService documentService;

    @TempDir
    Path tempDir;

    private AppUser actor;
    private Claim claim;

    private static final long COMPANY_ID = 7L;
    private static final long CLAIM_ID = 101L;
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    @BeforeEach
    void setUp() {

        documentRepository = mock(ClaimDocumentRepository.class);
        claimRepository = mock(ClaimRepository.class);
        currentUserService = mock(CurrentUserService.class);

        ClaimFlowProperties properties = new ClaimFlowProperties();
        properties.getStorage().setDocuments(tempDir.toString());

        documentService = new DocumentService(
                documentRepository,
                claimRepository,
                currentUserService,
                properties
        );

        actor = new AppUser();
        actor.setId(5L);
        actor.setCompanyId(COMPANY_ID);

        claim = new Claim();
        claim.setId(CLAIM_ID);
        claim.setCompanyId(COMPANY_ID);

        when(currentUserService.requireCompany(COMPANY_ID))
                .thenReturn(actor);

        when(claimRepository.findByIdAndCompanyId(CLAIM_ID, COMPANY_ID))
                .thenReturn(Optional.of(claim));

        when(documentRepository.save(any(ClaimDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void shouldUploadValidPdf() throws Exception {

        byte[] pdfContent = {
                '%', 'P', 'D', 'F', '-', '1', '.', '7'
        };

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "invoice.pdf",
                "application/pdf",
                pdfContent
        );

        ClaimDocument result = documentService.upload(
                COMPANY_ID,
                CLAIM_ID,
                DocType.GARAGE_BILL,
                file
        );

        assertNotNull(result);
        assertEquals("application/pdf", result.getDetectedType());
        assertEquals(pdfContent.length, result.getByteSize());
        assertEquals(DocType.GARAGE_BILL, result.getDocType());

        verify(documentRepository).save(any(ClaimDocument.class));

        Path savedFile = tempDir
                .resolve(String.valueOf(COMPANY_ID))
                .resolve(String.valueOf(CLAIM_ID))
                .resolve(result.getStorageKey());

        assertTrue(Files.exists(savedFile));
    }

    @Test
    void shouldRejectUnsupportedFile() {

        byte[] textContent = "This is a text document".getBytes();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "document.txt",
                "text/plain",
                textContent
        );

        assertThrows(RuntimeException.class, () ->
                documentService.upload(
                        COMPANY_ID,
                        CLAIM_ID,
                        DocType.GARAGE_BILL,
                        file
                )
        );

        verify(documentRepository, never()).save(any());
    }

    @Test
    void shouldRejectInvalidFileContentEvenIfNamedPdf() {

        byte[] invalidContent = "This is not a real PDF".getBytes();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "fake.pdf",
                "application/pdf",
                invalidContent
        );

        assertThrows(RuntimeException.class, () ->
                documentService.upload(
                        COMPANY_ID,
                        CLAIM_ID,
                        DocType.GARAGE_BILL,
                        file
                )
        );

        verify(documentRepository, never()).save(any());
    }

    @Test
    void shouldRejectFileLargerThan10MB() {

        byte[] largeContent = new byte[(int) MAX_FILE_SIZE + 1];

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.pdf",
                "application/pdf",
                largeContent
        );

        assertThrows(RuntimeException.class, () ->
                documentService.upload(
                        COMPANY_ID,
                        CLAIM_ID,
                        DocType.GARAGE_BILL,
                        file
                )
        );

        verify(documentRepository, never()).save(any());
    }

    @Test
    void shouldRejectEmptyFile() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.pdf",
                "application/pdf",
                new byte[0]
        );

        assertThrows(RuntimeException.class, () ->
                documentService.upload(
                        COMPANY_ID,
                        CLAIM_ID,
                        DocType.GARAGE_BILL,
                        file
                )
        );

        verify(documentRepository, never()).save(any());
    }

    @Test
    void shouldRejectMissingDocumentType() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "invoice.pdf",
                "application/pdf",
                new byte[] {'%', 'P', 'D', 'F'}
        );

        assertThrows(RuntimeException.class, () ->
                documentService.upload(
                        COMPANY_ID,
                        CLAIM_ID,
                        null,
                        file
                )
        );

        verify(documentRepository, never()).save(any());
    }
}
