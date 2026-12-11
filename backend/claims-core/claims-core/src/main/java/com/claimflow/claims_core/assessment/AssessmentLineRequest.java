package com.claimflow.claims_core.assessment;

import com.claimflow.claims_core.domain.LineType;
import com.claimflow.claims_core.domain.Material;
import java.math.BigDecimal;
import java.util.List;

public record AssessmentLineRequest(
        LineType lineType,
        String partName,
        Material material,
        BigDecimal claimed,
        BigDecimal paintMaterial,
        BigDecimal paintLabour,
        String remarks) {}
