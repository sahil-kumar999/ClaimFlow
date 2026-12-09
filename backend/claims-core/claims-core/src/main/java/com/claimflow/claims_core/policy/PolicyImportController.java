package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.security.CurrentUserService;
import java.security.Principal;
import java.util.List;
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
@RequestMapping("/api/v1/policy-imports")
public class PolicyImportController {

	private final PolicyImportService importService;
	private final CurrentUserService currentUserService;

	public PolicyImportController(PolicyImportService importService, CurrentUserService currentUserService) {
		this.importService = importService;
		this.currentUserService = currentUserService;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ImportBatch> upload(@RequestParam Long companyId, @RequestParam("file") MultipartFile file) throws Exception {
		var user = currentUserService.requireCompany(companyId);
		currentUserService.requireRole(user, com.claimflow.claims_core.domain.Role.ADMIN, com.claimflow.claims_core.domain.Role.HEAD_OF_MOTOR_CLAIMS, com.claimflow.claims_core.domain.Role.CLAIMS_MANAGER);
		return ResponseEntity.ok(importService.importCsv(user.getCompanyId(), user.getId(), file));
	}

	@GetMapping
	public ResponseEntity<List<ImportBatch>> list(@RequestParam Long companyId) {
		var user = currentUserService.requireCompany(companyId);
		return ResponseEntity.ok(importService.list(user.getCompanyId()));
	}

	@GetMapping("/{id}")
	public ResponseEntity<ImportBatch> get(@RequestParam Long companyId, @PathVariable long id) {
		var user = currentUserService.requireCompany(companyId);
		return ResponseEntity.ok(importService.get(user.getCompanyId(), id));
	}

	@GetMapping("/{id}/rows")
	public ResponseEntity<List<ImportRow>> rows(@RequestParam Long companyId, @PathVariable long id) {
		var user = currentUserService.requireCompany(companyId);
		return ResponseEntity.ok(importService.rows(user.getCompanyId(), id));
	}
}
