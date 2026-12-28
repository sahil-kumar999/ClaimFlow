package com.claimflow.claims_core.policy;

import static org.assertj.core.api.Assertions.assertThat;

import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.catalog.Branch;
import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.catalog.Company;
import com.claimflow.claims_core.catalog.CompanyRepository;
import com.claimflow.claims_core.domain.ImportStatus;
import com.claimflow.claims_core.domain.Role;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class PolicyImportServiceIntegrationTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

	@Autowired PolicyImportService policyImportService;
	@Autowired PolicyRepository policyRepository;
	@Autowired ImportBatchRepository importBatchRepository;
	@Autowired ImportRowRepository importRowRepository;
	@Autowired CompanyRepository companyRepository;
	@Autowired BranchRepository branchRepository;
	@Autowired AppUserRepository appUserRepository;

	@Test
	void repeatImportOfIdenticalFileDoesNotDuplicatePolicies() throws Exception {
		Company company = companyRepository.findAll().stream().filter(c -> "SGI".equals(c.getCode())).findFirst().orElseThrow();
		branchRepository.findByCompanyIdAndCode(company.getId(), "PNQ").orElseGet(() -> {
			Branch b = new Branch();
			b.setCompanyId(company.getId());
			b.setCode("PNQ");
			b.setName("Pune");
			return branchRepository.save(b);
		});
		AppUser user = appUserRepository.findByUsername("import-admin").orElseGet(() -> {
			AppUser u = new AppUser();
			u.setCompanyId(company.getId());
			u.setUsername("import-admin");
			u.setPasswordHash("test");
			u.setFullName("Import Admin");
			u.setRole(Role.ADMIN);
			u.setActive(true);
			return appUserRepository.save(u);
		});

		String csv = String.join("\n",
				"POL_NO,INSURED,MOBILE,REG_NO,MAKE_MODEL,MFG_YR,IDV,COVER,START_DT,END_DT,NCB,ADDON,BRANCH",
				"SGI/PNQ/24/900001,Test User,9999999999,MH12AB1234,Hyundai i20,2022,500000,COMPREHENSIVE,2024-04-01,2025-03-31,20,,PNQ",
				"SGI/PNQ/24/900002,Test User 2,9999999998,MH12AB1235,Maruti Swift,2021,400000,THIRD_PARTY,2024-04-01,2025-03-31,0,,PNQ");
		MockMultipartFile file1 = new MockMultipartFile("file", "policies.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

		ImportBatch batch1 = policyImportService.startImport(company.getId(), user.getId(), file1);
		assertThat(batch1.getStatus()).isEqualTo(ImportStatus.PENDING);
		policyImportService.processImport(batch1.getId());
		ImportBatch done1 = policyImportService.get(company.getId(), batch1.getId());
		assertThat(done1.getStatus()).isEqualTo(ImportStatus.COMPLETE);
		assertThat(done1.getErrorMessage()).isNull();
		assertThat(done1.getTotalRows()).isEqualTo(2);
		assertThat(done1.getLeftOutCount()).isEqualTo(0);
		assertThat(done1.getLoadedCount()).isEqualTo(2);
		assertThat(done1.getCorrectedCount()).isEqualTo(0);
		assertThat(importRowRepository.findByBatchIdOrderByRowNumber(done1.getId(), Pageable.unpaged()).getContent())
				.extracting(ImportRow::getDisposition)
				.containsExactly(com.claimflow.claims_core.domain.Disposition.LOADED, com.claimflow.claims_core.domain.Disposition.LOADED);

		long countAfterFirst = policyRepository.findAll().stream().filter(p -> p.getCompanyId().equals(company.getId()) && p.getPolicyNumber().startsWith("SGI/PNQ/24/90000")).count();
		assertThat(countAfterFirst).isEqualTo(2);

		MockMultipartFile file2 = new MockMultipartFile("file", "policies.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
		ImportBatch batch2 = policyImportService.startImport(company.getId(), user.getId(), file2);
		// identical file should be detected and previous completed batch returned (no reprocess)
		assertThat(batch2.getId()).isEqualTo(done1.getId());
		assertThat(batch2.getStatus()).isEqualTo(ImportStatus.COMPLETE);

		long countAfterSecond = policyRepository.findAll().stream().filter(p -> p.getCompanyId().equals(company.getId()) && p.getPolicyNumber().startsWith("SGI/PNQ/24/90000")).count();
		assertThat(countAfterSecond).isEqualTo(2);

		// only one batch record for this file content
		long batchesForSha = importBatchRepository.findByCompanyIdOrderByIdDesc(company.getId()).stream()
				.filter(b -> done1.getFileSha256().equals(b.getFileSha256())).count();
		assertThat(batchesForSha).isEqualTo(1);
	}
}
