package com.claimflow.claims_core.policy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class PolicyImportWorker {
	private static final Logger log = LoggerFactory.getLogger(PolicyImportWorker.class);
	private final PolicyImportService policyImportService;

	public PolicyImportWorker(PolicyImportService policyImportService) {
		this.policyImportService = policyImportService;
	}

	@Async
	public void processAsync(long batchId) {
		try {
			policyImportService.processImport(batchId);
		} catch (Exception e) {
			// processImport already marks batch FAILED; this is a safety net.
			log.error("Unexpected policy import worker failure batchId={}", batchId, e);
		}
	}
}
