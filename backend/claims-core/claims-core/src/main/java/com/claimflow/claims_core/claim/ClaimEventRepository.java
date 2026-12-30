package com.claimflow.claims_core.claim;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimEventRepository extends JpaRepository<ClaimEvent, Long> {
	List<ClaimEvent> findByClaimIdOrderByCreatedAtAscIdAsc(Long claimId);
}
