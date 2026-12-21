package com.claimflow.claims_core.policy;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImportBatchRepository extends JpaRepository<ImportBatch, Long> {
	Optional<ImportBatch> findByIdAndCompanyId(Long id, Long companyId);
	List<ImportBatch> findByCompanyIdOrderByIdDesc(Long companyId);
	Optional<ImportBatch> findTopByCompanyIdAndFileSha256AndStatusOrderByIdDesc(Long companyId, String fileSha256, com.claimflow.claims_core.domain.ImportStatus status);
	Optional<ImportBatch> findTopByCompanyIdAndFileSha256OrderByIdDesc(Long companyId, String fileSha256);
}
