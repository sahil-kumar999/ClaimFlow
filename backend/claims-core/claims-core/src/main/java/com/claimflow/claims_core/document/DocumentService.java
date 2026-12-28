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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private final ClaimDocumentRepository documentRepository;
    private final ClaimRepository claimRepository;
    private final CurrentUserService currentUserService;
    private final ClaimFlowProperties properties;
    private final DocumentContentValidator validator;

    public DocumentService(ClaimDocumentRepository documentRepository, ClaimRepository claimRepository,
            CurrentUserService currentUserService, ClaimFlowProperties properties,
            DocumentContentValidator validator) {
        this.documentRepository = documentRepository;
        this.claimRepository = claimRepository;
        this.currentUserService = currentUserService;
        this.properties = properties;
        this.validator = validator;
    }

    @Transactional
    public ClaimDocument upload(long companyId, long claimId, DocType docType, MultipartFile file) throws IOException {
        var actor = currentUserService.requireCompany(companyId);
        Claim claim = claimRepository.findByIdAndCompanyId(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        enforceVisibility(actor, claim);
        if (docType == null) throw ApiException.validation("docType is required.");

        // Validate size, extension and real file content BEFORE writing anything to disk or DB.
        var validated = validator.validateAndRead(docType, file);
        String original = sanitize(file.getOriginalFilename() == null ? "upload.bin" : file.getOriginalFilename());
        String storageKey = UUID.randomUUID().toString().replace("-", "") + "-" + original;
        if (storageKey.length() > 80) {
            int dot = original.lastIndexOf('.');
            String ext = dot > 0 && original.length() - dot <= 8 ? original.substring(dot) : "";
            storageKey = UUID.randomUUID().toString().replace("-", "") + ext;
        }

        Path dir = Path.of(properties.getStorage().getDocuments(), String.valueOf(actor.getCompanyId()), String.valueOf(claimId))
                .toAbsolutePath().normalize();
        Files.createDirectories(dir);
        Path target = dir.resolve(storageKey).normalize();
        if (!target.startsWith(dir)) throw ApiException.validation("Invalid file name.");
        Files.write(target, validated.bytes());

        ClaimDocument doc = new ClaimDocument();
        doc.setCompanyId(claim.getCompanyId());
        doc.setClaimId(claim.getId());
        doc.setDocType(docType);
        doc.setDetectedType(validated.detectedType());
        doc.setByteSize(validated.bytes().length);
        doc.setStorageKey(storageKey);
        doc.setUploadedBy(actor.getId());
        doc.setUploadedAt(Instant.now());
        return documentRepository.save(doc);
    }

    @Transactional(readOnly = true)
    public List<ClaimDocument> list(long companyId, long claimId) {
        var actor = currentUserService.requireCompany(companyId);
        Claim claim = claimRepository.findByIdAndCompanyId(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        enforceVisibility(actor, claim);
        return documentRepository.findByClaimIdOrderByUploadedAtAsc(claim.getId());
    }

    @Transactional(readOnly = true)
    public Resource download(long companyId, long claimId, long docId) {
        var actor = currentUserService.requireCompany(companyId);
        Claim claim = claimRepository.findByIdAndCompanyId(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        enforceVisibility(actor, claim);
        ClaimDocument doc = documentRepository.findByIdAndClaimId(docId, claim.getId()).orElseThrow(ApiException::notFound);
        Path path = Path.of(properties.getStorage().getDocuments(), String.valueOf(actor.getCompanyId()), String.valueOf(claimId), doc.getStorageKey())
                .toAbsolutePath().normalize();
        if (!path.startsWith(Path.of(properties.getStorage().getDocuments()).toAbsolutePath().normalize())) {
            throw ApiException.notFound();
        }
        if (!Files.exists(path)) throw ApiException.of(HttpStatus.NOT_FOUND, "NOT_FOUND", "File not found.");
        return new FileSystemResource(path);
    }

    @Transactional(readOnly = true)
    public ClaimDocument getMeta(long companyId, long claimId, long docId) {
        var actor = currentUserService.requireCompany(companyId);
        Claim claim = claimRepository.findByIdAndCompanyId(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        enforceVisibility(actor, claim);
        return documentRepository.findByIdAndClaimId(docId, claim.getId()).orElseThrow(ApiException::notFound);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> requirements(long companyId, long claimId) {
        var actor = currentUserService.requireCompany(companyId);
        Claim claim = claimRepository.findByIdAndCompanyId(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        enforceVisibility(actor, claim);
        Set<DocType> present = documentRepository.findByClaimIdOrderByUploadedAtAsc(claim.getId()).stream()
                .map(ClaimDocument::getDocType).collect(Collectors.toSet());
        List<DocType> required = RequiredDocuments.forClaim(claim);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("claimType", RequiredDocuments.claimType(claim));
        result.put("required", required);
        result.put("present", required.stream().filter(present::contains).toList());
        result.put("missing", RequiredDocuments.missing(required, present));
        result.put("maxFileSizeBytes", properties.getDocuments().getMaxFileSize().toBytes());
        result.put("allowedTypes", DocumentContentValidator.allowedMimeTypes());
        return result;
    }

    public void enforceVisibility(com.claimflow.claims_core.catalog.AppUser actor, Claim claim) {
        if (actor.getRole() == Role.SURVEYOR && !actor.getId().equals(claim.getAssignedSurveyorId())) {
            throw ApiException.notFound();
        }
    }

    private static String sanitize(String name) {
        return name.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
