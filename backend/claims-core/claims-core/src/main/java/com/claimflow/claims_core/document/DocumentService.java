
package com.claimflow.claims_core.document;

import com.claimflow.claims_core.claim.Claim;
import com.claimflow.claims_core.claim.ClaimRepository;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.common.ClaimFlowProperties;
import com.claimflow.claims_core.domain.DocType;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.security.CurrentUserService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    private final ClaimDocumentRepository documentRepository;
    private final ClaimRepository claimRepository;
    private final CurrentUserService currentUserService;
    private final ClaimFlowProperties properties;

    public DocumentService(
            ClaimDocumentRepository documentRepository,
            ClaimRepository claimRepository,
            CurrentUserService currentUserService,
            ClaimFlowProperties properties) {

        this.documentRepository = documentRepository;
        this.claimRepository = claimRepository;
        this.currentUserService = currentUserService;
        this.properties = properties;
    }

    @Transactional
    public ClaimDocument upload(
            long companyId,
            long claimId,
            DocType docType,
            MultipartFile file) throws IOException {

        var actor = currentUserService.requireCompany(companyId);

        Claim claim = claimRepository
                .findByIdAndCompanyId(claimId, actor.getCompanyId())
                .orElseThrow(ApiException::notFound);

        enforceVisibility(actor, claim);

        // Validate document type.
        if (docType == null) {
            throw ApiException.validation("docType is required.");
        }

        // Validate uploaded file.
        if (file == null || file.isEmpty()) {
            throw ApiException.validation("File is required.");
        }

        // Enforce maximum file size of 10 MB.
        if (file.getSize() > MAX_FILE_SIZE) {
            throw ApiException.validation(
                    "File size must not exceed 10 MB.");
        }

        // Read actual file content.
        byte[] fileBytes = file.getBytes();

        // Check actual byte size.
        if (fileBytes.length > MAX_FILE_SIZE) {
            throw ApiException.validation(
                    "File size must not exceed 10 MB.");
        }

        // Detect actual file type using file signatures.
        String detectedType = FileSniffer.detect(fileBytes);

        if (detectedType == null) {
            throw ApiException.validation(
                    "Unsupported or invalid file format. Upload a PDF, JPEG, PNG or WEBP file.");
        }

        // Sanitize original filename.
        String original = file.getOriginalFilename() == null
                ? "upload.bin"
                : sanitize(file.getOriginalFilename());

        // Generate unique storage filename.
        String storageKey = UUID.randomUUID()
                .toString()
                .replace("-", "") + "-" + original;

        if (storageKey.length() > 80) {
            storageKey = storageKey.substring(0, 80);
        }

        // Create company-specific document directory.
        Path dir = Path.of(
                properties.getStorage().getDocuments(),
                String.valueOf(actor.getCompanyId()),
                String.valueOf(claimId)
        ).toAbsolutePath().normalize();

        Files.createDirectories(dir);

        Path target = dir.resolve(storageKey).normalize();

        if (!target.startsWith(dir)) {
            throw ApiException.validation("Invalid file name.");
        }

        // Save file after successful validation.
        Files.write(target, fileBytes);

        // Save document metadata.
        ClaimDocument doc = new ClaimDocument();

        doc.setCompanyId(claim.getCompanyId());
        doc.setClaimId(claim.getId());
        doc.setDocType(docType);
        doc.setDetectedType(detectedType);
        doc.setByteSize(fileBytes.length);
        doc.setStorageKey(storageKey);
        doc.setUploadedBy(actor.getId());
        doc.setUploadedAt(Instant.now());

        return documentRepository.save(doc);
    }

    @Transactional(readOnly = true)
    public List<ClaimDocument> list(long companyId, long claimId) {

        var actor = currentUserService.requireCompany(companyId);

        Claim claim = claimRepository
                .findByIdAndCompanyId(claimId, actor.getCompanyId())
                .orElseThrow(ApiException::notFound);

        enforceVisibility(actor, claim);

        return documentRepository
                .findByClaimIdOrderByUploadedAtAsc(claim.getId());
    }

    @Transactional(readOnly = true)
    public Resource download(long companyId, long claimId, long docId) {

        var actor = currentUserService.requireCompany(companyId);

        Claim claim = claimRepository
                .findByIdAndCompanyId(claimId, actor.getCompanyId())
                .orElseThrow(ApiException::notFound);

        enforceVisibility(actor, claim);

        ClaimDocument doc = documentRepository
                .findByIdAndClaimId(docId, claim.getId())
                .orElseThrow(ApiException::notFound);

        Path path = Path.of(
                properties.getStorage().getDocuments(),
                String.valueOf(actor.getCompanyId()),
                String.valueOf(claimId),
                doc.getStorageKey()
        ).toAbsolutePath().normalize();

        if (!Files.exists(path)) {
            throw ApiException.of(
                    HttpStatus.NOT_FOUND,
                    "NOT_FOUND",
                    "File not found."
            );
        }

        return new FileSystemResource(path);
    }

    @Transactional(readOnly = true)
    public ClaimDocument getMeta(long companyId, long claimId, long docId) {

        var actor = currentUserService.requireCompany(companyId);

        Claim claim = claimRepository
                .findByIdAndCompanyId(claimId, actor.getCompanyId())
                .orElseThrow(ApiException::notFound);

        enforceVisibility(actor, claim);

        return documentRepository
                .findByIdAndClaimId(docId, claim.getId())
                .orElseThrow(ApiException::notFound);
    }

    @Transactional(readOnly = true)
    public List<DocType> missing(long companyId, long claimId) {

        var actor = currentUserService.requireCompany(companyId);

        Claim claim = claimRepository
                .findByIdAndCompanyId(claimId, actor.getCompanyId())
                .orElseThrow(ApiException::notFound);

        enforceVisibility(actor, claim);

        Set<DocType> present = documentRepository
                .findByClaimIdOrderByUploadedAtAsc(claim.getId())
                .stream()
                .map(ClaimDocument::getDocType)
                .collect(Collectors.toSet());

        return RequiredDocuments.missing(present);
    }

    public void enforceVisibility(
            com.claimflow.claims_core.catalog.AppUser actor,
            Claim claim) {

        if (actor.getRole() == Role.SURVEYOR
                && !actor.getId().equals(claim.getAssignedSurveyorId())) {

            throw ApiException.notFound();
        }
    }

    private static String sanitize(String name) {
        return name.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
