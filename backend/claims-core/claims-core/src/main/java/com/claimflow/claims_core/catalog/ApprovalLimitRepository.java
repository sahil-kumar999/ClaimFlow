package com.claimflow.claims_core.catalog;

import com.claimflow.claims_core.domain.Role;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalLimitRepository extends JpaRepository<ApprovalLimit, Long> {
	Optional<ApprovalLimit> findByCompanyIdAndRole(Long companyId, Role role);
}
