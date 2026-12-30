package com.claimflow.claims_core.assessment;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssessmentRepository extends JpaRepository<Assessment, Long> {
	Optional<Assessment> findFirstByClaimIdOrderByVersionNoDesc(Long claimId);

	@Query("select coalesce(max(a.versionNo), 0) from Assessment a where a.claimId = :claimId")
	int maxVersion(@Param("claimId") Long claimId);
}
