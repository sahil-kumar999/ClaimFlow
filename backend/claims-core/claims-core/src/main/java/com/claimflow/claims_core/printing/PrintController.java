package com.claimflow.claims_core.printing;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/claims/{claimId}/print")
public class PrintController {
    private final PrintService printService;

    public PrintController(PrintService printService) {
        this.printService = printService;
    }

    @GetMapping(value = "/assessment-sheet", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> assessmentSheet(@RequestParam Long companyId, @PathVariable long claimId) {
        return ResponseEntity.ok(printService.assessmentSheet(companyId, claimId));
    }

    @GetMapping(value = "/approval-note", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> approvalNote(@RequestParam Long companyId, @PathVariable long claimId) {
        return ResponseEntity.ok(printService.approvalNote(companyId, claimId));
    }
}
