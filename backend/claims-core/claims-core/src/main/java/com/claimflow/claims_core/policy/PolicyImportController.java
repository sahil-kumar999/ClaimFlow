package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.security.CurrentUserService;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
	private final PolicyImportWorker importWorker;
	private final CurrentUserService currentUserService;

	public PolicyImportController(PolicyImportService importService, PolicyImportWorker importWorker, CurrentUserService currentUserService) {
		this.importService = importService;
		this.importWorker = importWorker;
		this.currentUserService = currentUserService;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ImportBatch> upload(@RequestParam Long companyId, @RequestParam("file") MultipartFile file) throws Exception {
		var user = currentUserService.requireCompany(companyId);
		currentUserService.requireRole(user, com.claimflow.claims_core.domain.Role.ADMIN, com.claimflow.claims_core.domain.Role.HEAD_OF_MOTOR_CLAIMS, com.claimflow.claims_core.domain.Role.CLAIMS_MANAGER);
		ImportBatch batch = importService.startImport(user.getCompanyId(), user.getId(), file);
		// process async when newly created pending batch; identical completed batch is returned as-is
		if (batch.getStatus() == com.claimflow.claims_core.domain.ImportStatus.PENDING) {
			Long batchId = batch.getId();
			if (TransactionSynchronizationManager.isSynchronizationActive()) {
				TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
					@Override
					public void afterCommit() {
						importWorker.processAsync(batchId);
					}
				});
			} else {
				importWorker.processAsync(batchId);
			}
		}
		return ResponseEntity.accepted().body(batch);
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
