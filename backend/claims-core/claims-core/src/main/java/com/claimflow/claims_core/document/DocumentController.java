package com.claimflow.claims_core.document;

import com.claimflow.claims_core.domain.DocType;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/claims/{claimId}/documents")
public class DocumentController {
    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ClaimDocument> upload(@RequestParam Long companyId, @PathVariable long claimId,
            @RequestParam DocType docType, @RequestParam("file") MultipartFile file) throws Exception {
        return ResponseEntity.ok(documentService.upload(companyId, claimId, docType, file));
    }

    @GetMapping
    public ResponseEntity<List<ClaimDocument>> list(@RequestParam Long companyId, @PathVariable long claimId) {
        return ResponseEntity.ok(documentService.list(companyId, claimId));
    }

    @GetMapping("/missing")
    public ResponseEntity<Map<String, Object>> missing(@RequestParam Long companyId, @PathVariable long claimId) {
        var missing = documentService.missing(companyId, claimId);
        return ResponseEntity.ok(Map.of("missing", missing));
    }

    @GetMapping("/{docId}/download")
    public ResponseEntity<Resource> download(@RequestParam Long companyId, @PathVariable long claimId, @PathVariable long docId) {
        var meta = documentService.getMeta(companyId, claimId, docId);
        Resource resource = documentService.download(companyId, claimId, docId);
        String ct = meta.getDetectedType() == null ? "application/octet-stream" : meta.getDetectedType();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + meta.getStorageKey() + "\"")
                .contentType(MediaType.parseMediaType(ct))
                .body(resource);
    }
}
