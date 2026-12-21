package com.claimflow.claims_core.assessment;

import java.math.BigDecimal;
import java.util.List;

public record AssessmentRequest(
        boolean zeroDepApplied,
        BigDecimal voluntaryExcessOverride,
        List<AssessmentLineRequest> lines) {}
