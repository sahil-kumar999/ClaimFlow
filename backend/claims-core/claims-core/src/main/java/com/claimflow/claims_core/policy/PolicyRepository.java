package com.claimflow.claims_core.policy;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PolicyRepository extends JpaRepository<Policy, Long> {
	Optional<Policy> findByIdAndCompanyId(Long id, Long companyId);
	Optional<Policy> findByCompanyIdAndPolicyNumber(Long companyId, String policyNumber);

	@Query("""
			select p from Policy p
			where p.companyId = :companyId
			and (
			  p.policyNumber = :policyNumber
			  or p.registrationNumber = :registration
			  or (:mobile <> '' and p.mobile = :mobile)
			)
			order by p.startDate desc
			""")
	List<Policy> search(
			@Param("companyId") Long companyId,
			@Param("policyNumber") String policyNumber,
			@Param("registration") String registration,
			@Param("mobile") String mobile);
}
