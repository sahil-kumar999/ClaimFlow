package com.claimflow.claims_core.claim;

import com.claimflow.claims_core.domain.SettlementMode;
import com.claimflow.claims_core.domain.Stage;
import com.claimflow.claims_core.domain.VehicleClass;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ClaimDto(
		Long id, Long companyId, Long branchId, Long policyId, String claimNumber, String financialYear, int sequenceNumber,
		Stage stage, LocalDate dateOfLoss, LocalDate reportedOn, String registrationNumber, VehicleClass vehicleClass,
		Integer engineCc, BigDecimal voluntaryExcess, String managerNote, String incidentNote, String garageName,
		SettlementMode settlementMode, Long assignedSurveyorId, Long createdBy, Instant createdAt) {
	public static ClaimDto from(Claim c) {
		return new ClaimDto(c.getId(), c.getCompanyId(), c.getBranchId(), c.getPolicyId(), c.getClaimNumber(), c.getFinancialYear(),
				c.getSequenceNumber(), c.getStage(), c.getDateOfLoss(), c.getReportedOn(), c.getRegistrationNumber(), c.getVehicleClass(),
				c.getEngineCc(), c.getVoluntaryExcess(), c.getManagerNote(), c.getIncidentNote(), c.getGarageName(),
				c.getSettlementMode(), c.getAssignedSurveyorId(), c.getCreatedBy(), c.getCreatedAt());
	}
	public static List<ClaimDto> from(List<Claim> list) { return list.stream().map(ClaimDto::from).toList(); }
}
