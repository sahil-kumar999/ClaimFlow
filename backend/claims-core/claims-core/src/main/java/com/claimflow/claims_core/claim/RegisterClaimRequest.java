package com.claimflow.claims_core.claim;

import com.claimflow.claims_core.domain.SettlementMode;
import com.claimflow.claims_core.domain.Stage;
import com.claimflow.claims_core.domain.VehicleClass;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;

public record RegisterClaimRequest(
		@NotNull Long companyId,
		@NotNull Long policyId,
		@NotNull LocalDate dateOfLoss,
		@NotNull LocalDate reportedOn,
		@NotBlank String registrationNumber,
		@NotNull VehicleClass vehicleClass,
		Integer engineCc,
		@PositiveOrZero BigDecimal voluntaryExcess,
		String managerNote,
		@NotBlank String incidentNote,
		String garageName,
		@NotNull SettlementMode settlementMode) {
}
