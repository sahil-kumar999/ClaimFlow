package com.claimflow.claims_core.assessment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AssessmentLineDto(int lineNo, String lineType, String partName, String material, BigDecimal claimed,
        BigDecimal depPercent, BigDecimal admissible, String remarks, String explanation) {
    public static AssessmentLineDto from(AssessmentLine l) {
        return new AssessmentLineDto(l.getLineNo(), l.getLineType().name(), l.getPartName(),
                l.getMaterial() == null ? null : l.getMaterial().name(), l.getClaimed(), l.getDepPercent(),
                l.getAdmissible(), l.getRemarks(), l.getExplanation());
    }
}
