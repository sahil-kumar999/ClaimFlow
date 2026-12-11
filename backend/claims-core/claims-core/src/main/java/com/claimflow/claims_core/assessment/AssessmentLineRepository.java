package com.claimflow.claims_core.assessment;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentLineRepository extends JpaRepository<AssessmentLine, Long> {
	List<AssessmentLine> findByAssessmentIdOrderByLineNo(Long assessmentId);
}
