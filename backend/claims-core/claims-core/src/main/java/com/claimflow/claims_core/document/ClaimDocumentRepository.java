package com.claimflow.claims_core.document;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimDocumentRepository extends JpaRepository<ClaimDocument, Long> {
	List<ClaimDocument> findByClaimIdOrderByUploadedAtAsc(Long claimId);
	Optional<ClaimDocument> findByIdAndClaimId(Long id, Long claimId);
}
