package com.claimflow.claims_core.assessment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AssessmentDto(Long id, Long claimId, int versionNo, Long assessorId, boolean zeroDepApplied,
        String vehicleAgeLabel, BigDecimal compulsoryExcess, BigDecimal voluntaryExcess, BigDecimal grossClaimed,
        BigDecimal admissible, BigDecimal payable, boolean repairOver75, boolean payableOverIdv, boolean stopped,
        String explanation, Instant createdAt, List<AssessmentLineDto> lines) {
    public static AssessmentDto from(Assessment a, List<AssessmentLine> lines) {
        return new AssessmentDto(a.getId(), a.getClaimId(), a.getVersionNo(), a.getAssessorId(), a.isZeroDepApplied(),
                a.getVehicleAgeLabel(), a.getCompulsoryExcess(), a.getVoluntaryExcess(), a.getGrossClaimed(),
                a.getAdmissible(), a.getPayable(), a.isRepairOver75(), a.isPayableOverIdv(), a.isStopped(),
                a.getExplanation(), a.getCreatedAt(), lines.stream().map(AssessmentLineDto::from).toList());
    }
}
