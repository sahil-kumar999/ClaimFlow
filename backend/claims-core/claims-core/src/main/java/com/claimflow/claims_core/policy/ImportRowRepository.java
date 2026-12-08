package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.domain.Disposition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImportRowRepository extends JpaRepository<ImportRow, Long> {
	Page<ImportRow> findByBatchIdOrderByRowNumber(Long batchId, Pageable pageable);
	Page<ImportRow> findByBatchIdAndDispositionOrderByRowNumber(Long batchId, Disposition disposition, Pageable pageable);
	long countByBatchIdAndDisposition(Long batchId, Disposition disposition);
	long countByBatchId(Long batchId);
}
