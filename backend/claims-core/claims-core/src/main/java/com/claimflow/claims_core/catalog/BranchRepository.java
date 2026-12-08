package com.claimflow.claims_core.catalog;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<Branch, Long> {
	Optional<Branch> findByCompanyIdAndCode(Long companyId, String code);
	List<Branch> findByCompanyIdOrderByCode(Long companyId);
	Optional<Branch> findByIdAndCompanyId(Long id, Long companyId);
}
