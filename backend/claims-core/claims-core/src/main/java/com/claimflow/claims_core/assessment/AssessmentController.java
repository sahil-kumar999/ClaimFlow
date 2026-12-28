package com.claimflow.claims_core.assessment;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/claims/{claimId}")
public class AssessmentController {
    private final AssessmentService assessmentService;

    public AssessmentController(AssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @PostMapping("/assessments")
    public ResponseEntity<AssessmentDto> create(@RequestParam Long companyId, @PathVariable long claimId,
            @Valid @RequestBody AssessmentRequest request) {
        return ResponseEntity.ok(assessmentService.create(companyId, claimId, request));
    }

    @GetMapping("/assessments/latest")
    public ResponseEntity<AssessmentDto> latest(@RequestParam Long companyId, @PathVariable long claimId) {
        return ResponseEntity.ok(assessmentService.latest(companyId, claimId));
    }

    @PostMapping("/approve")
    public ResponseEntity<?> approve(@RequestParam Long companyId, @PathVariable long claimId,
            @RequestBody(required = false) java.util.Map<String, String> body) {
        String note = body == null ? null : body.get("note");
        var claim = assessmentService.approve(companyId, claimId, note);
        return ResponseEntity.ok(java.util.Map.of("claimId", claim.getId(), "status", claim.getStage().name()));
    }
}
