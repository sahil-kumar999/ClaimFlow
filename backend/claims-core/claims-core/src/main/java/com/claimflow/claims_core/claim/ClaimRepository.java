package com.claimflow.claims_core.claim;

import com.claimflow.claims_core.domain.Stage;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Claim c where c.id = :id and c.companyId = :companyId")
	Optional<Claim> lock(@Param("id") Long id, @Param("companyId") Long companyId);

	Optional<Claim> findByIdAndCompanyId(Long id, Long companyId);

	@Query("""
			select c from Claim c
			where c.companyId = :companyId
			and (:stage is null or c.stage = :stage)
			and (:surveyorId is null or c.assignedSurveyorId = :surveyorId)
			and (:allBranches = true or c.branchId in :branchIds)
			order by c.createdAt desc
			""")
	java.util.List<Claim> list(
			@Param("companyId") Long companyId,
			@Param("stage") Stage stage,
			@Param("surveyorId") Long surveyorId,
			@Param("allBranches") boolean allBranches,
			@Param("branchIds") Collection<Long> branchIds,
			Pageable pageable);

	@Query(value = """
			SELECT COUNT(*) FROM claim c
			WHERE c.company_id = :companyId
			AND c.policy_id = :policyId
			AND c.stage <> 'CANCELLED'
			AND c.date_of_loss BETWEEN :from AND :to
			AND c.id <> :excludeId
			AND EXISTS (
			  SELECT 1 FROM assessment a
			  WHERE a.claim_id = c.id
			  AND a.zero_dep_applied = TRUE
			  AND a.version_no = (SELECT MAX(a2.version_no) FROM assessment a2 WHERE a2.claim_id = c.id)
			)
			""", nativeQuery = true)
	int countZeroDepUsed(
			@Param("companyId") long companyId,
			@Param("policyId") long policyId,
			@Param("from") LocalDate from,
			@Param("to") LocalDate to,
			@Param("excludeId") long excludeId);
}
