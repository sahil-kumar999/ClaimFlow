package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.domain.CoverType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PolicyDto(
		Long id,
		Long companyId,
		Long branchId,
		String policyNumber,
		String insuredName,
		String mobile,
		String registrationNumber,
		String makeModel,
		int manufactureYear,
		BigDecimal idv,
		CoverType coverType,
		LocalDate startDate,
		LocalDate endDate,
		Integer ncb,
		String addons) {
	public static PolicyDto from(Policy p) {
		return new PolicyDto(p.getId(), p.getCompanyId(), p.getBranchId(), p.getPolicyNumber(), p.getInsuredName(),
				p.getMobile(), p.getRegistrationNumber(), p.getMakeModel(), p.getManufactureYear(), p.getIdv(),
				p.getCoverType(), p.getStartDate(), p.getEndDate(), p.getNcb(), p.getAddons());
	}
	public static List<PolicyDto> from(List<Policy> list) { return list.stream().map(PolicyDto::from).toList(); }
}
