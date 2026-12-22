package com.claimflow.claims_core.claim;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.catalog.Branch;
import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.catalog.Company;
import com.claimflow.claims_core.catalog.CompanyRepository;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.domain.CoverType;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.domain.SettlementMode;
import com.claimflow.claims_core.domain.Stage;
import com.claimflow.claims_core.domain.VehicleClass;
import com.claimflow.claims_core.policy.Policy;
import com.claimflow.claims_core.policy.PolicyRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class ClaimCompanySecurityIntegrationTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

	@Autowired ClaimService claimService;
	@Autowired CompanyRepository companyRepository;
	@Autowired BranchRepository branchRepository;
	@Autowired AppUserRepository appUserRepository;
	@Autowired PolicyRepository policyRepository;
	@Autowired ClaimRepository claimRepository;

	@AfterEach
	void clearSecurityContext() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void userCannotReadClaimFromAnotherCompany() {
		Company companyA = createCompany("CROSS-A", "Cross-company A");
		Company companyB = createCompany("CROSS-B", "Cross-company B");
		AppUser userA = createUser(companyA, "cross-user-a");
		AppUser userB = createUser(companyB, "cross-user-b");

		Claim claimA = createClaim(companyA, userA, "CROSS-A-001");
		Claim claimB = createClaim(companyB, userB, "CROSS-B-001");

		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken(
						userA.getUsername(),
						null,
						List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));

		assertThatThrownBy(() -> claimService.get(companyB.getId(), claimB.getId()))
				.isInstanceOf(ApiException.class)
				.satisfies(error -> {
					ApiException apiException = (ApiException) error;
					org.assertj.core.api.Assertions.assertThat(apiException.getStatus())
							.isEqualTo(HttpStatus.FORBIDDEN);
				});

		org.assertj.core.api.Assertions.assertThat(claimService.get(companyA.getId(), claimA.getId()))
				.extracting(Claim::getId)
				.isEqualTo(claimA.getId());
	}

	private Company createCompany(String code, String name) {
		Company company = new Company();
		company.setCode(code);
		company.setName(name);
		return companyRepository.save(company);
	}

	private AppUser createUser(Company company, String username) {
		AppUser user = new AppUser();
		user.setCompanyId(company.getId());
		user.setUsername(username);
		user.setPasswordHash("test");
		user.setFullName(username);
		user.setRole(Role.ADMIN);
		user.setActive(true);
		return appUserRepository.save(user);
	}

	private Claim createClaim(Company company, AppUser creator, String claimNumber) {
		Branch branch = new Branch();
		branch.setCompanyId(company.getId());
		branch.setCode("BR-" + company.getCode());
		branch.setName("Branch " + company.getCode());
		branch = branchRepository.save(branch);

		Policy policy = new Policy();
		policy.setCompanyId(company.getId());
		policy.setBranchId(branch.getId());
		policy.setPolicyNumber("POL-" + company.getCode());
		policy.setInsuredName("Insured " + company.getCode());
		policy.setRegistrationNumber("REG-" + company.getCode());
		policy.setManufactureYear(2024);
		policy.setIdv(BigDecimal.valueOf(500000));
		policy.setCoverType(CoverType.COMPREHENSIVE);
		policy.setStartDate(LocalDate.of(2026, 1, 1));
		policy.setEndDate(LocalDate.of(2026, 12, 31));
		policy.setAddons("");
		policy.setFingerprint("fingerprint-" + company.getCode());
		policy.setLoadedAt(Instant.now());
		policy = policyRepository.save(policy);

		Claim claim = new Claim();
		claim.setCompanyId(company.getId());
		claim.setBranchId(branch.getId());
		claim.setPolicyId(policy.getId());
		claim.setClaimNumber(claimNumber);
		claim.setSequenceNumber(1);
		claim.setFinancialYear("2026-2027");
		claim.setStage(Stage.REGISTERED);
		claim.setDateOfLoss(LocalDate.of(2026, 6, 1));
		claim.setReportedOn(LocalDate.of(2026, 6, 2));
		claim.setRegistrationNumber("REG-" + company.getCode());
		claim.setVehicleClass(VehicleClass.CAR);
		claim.setVoluntaryExcess(BigDecimal.ZERO);
		claim.setIncidentNote("Test incident");
		claim.setSettlementMode(SettlementMode.CASHLESS);
		claim.setCreatedBy(creator.getId());
		claim.setCreatedAt(Instant.now());
		return claimRepository.save(claim);
	}
}
