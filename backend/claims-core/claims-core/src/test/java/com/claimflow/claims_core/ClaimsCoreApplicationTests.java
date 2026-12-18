
package com.claimflow.claims_core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.catalog.Company;
import com.claimflow.claims_core.catalog.CompanyRepository;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.domain.Disposition;
import com.claimflow.claims_core.domain.ImportStatus;
import com.claimflow.claims_core.policy.ImportBatch;
import com.claimflow.claims_core.policy.ImportBatchRepository;
import com.claimflow.claims_core.policy.ImportRowRepository;
import com.claimflow.claims_core.policy.PolicyImportService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class ClaimsCoreApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private PolicyImportService importService;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private ImportRowRepository importRowRepository;

    @Autowired
    private ImportBatchRepository importBatchRepository;

    @Test
    void importsCsvAndMatchesDatabaseRowCount() throws Exception {

        Company company = companyRepository.findByCode("SGI")
                .orElseThrow();

        AppUser user = new AppUser();
        user.setCompanyId(company.getId());
        user.setUsername("rahul-test-user");
        user.setPasswordHash("test-password-hash");
        user.setFullName("Rahul Test");
        user.setRole(Role.CLAIMS_MANAGER);
        user.setActive(true);
        user = appUserRepository.save(user);

        String csv = """
        POL_NO,INSURED,MOBILE,REG_NO,MAKE_MODEL,MFG_YR,IDV,COVER,START_DT,END_DT,BRANCH,NCB,ADDON
        TESTPOL001,Test Customer,9876543210,MH12AB1234,Maruti Swift,2022,500000,COMPREHENSIVE,2026-01-01,2026-12-31,PNQ,20,ZD
        TESTPOL002,Another Customer,9876543211,MH14CD5678,Hyundai i20,2023,600000,COMPREHENSIVE,2026-01-01,2026-12-31,PNQ,20,ZD
        ,Invalid Customer,9876543212,MH15EF9012,Tata Nexon,2022,500000,COMPREHENSIVE,2026-01-01,2026-12-31,PNQ,20,ZD
        """;

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test-policy.csv",
                "text/csv",
                csv.getBytes()
        );

        // Start import
        ImportBatch batch = importService.startImport(
                company.getId(), user.getId(), file);

        assertEquals(ImportStatus.PENDING, batch.getStatus());

        // Process import synchronously for deterministic testing
        importService.processImport(batch.getId());

        // Reload updated batch
        batch = importBatchRepository.findById(batch.getId())
                .orElseThrow();

        long actualRows =
                importRowRepository.countByBatchId(batch.getId());

        System.out.println("Total rows: " + batch.getTotalRows());
        System.out.println("Loaded: " + batch.getLoadedCount());
        System.out.println("Corrected: " + batch.getCorrectedCount());
        System.out.println("Unchanged: " + batch.getUnchangedCount());
        System.out.println("Left out: " + batch.getLeftOutCount());
        System.out.println("Actual database rows: " + actualRows);

        assertEquals(ImportStatus.COMPLETE, batch.getStatus());
        assertEquals(3, batch.getTotalRows());
        assertEquals(3, actualRows);
        assertEquals(1, batch.getLeftOutCount());

        assertEquals(batch.getLoadedCount(),
                importRowRepository.countByBatchIdAndDisposition(
                        batch.getId(), Disposition.LOADED));

        assertEquals(batch.getCorrectedCount(),
                importRowRepository.countByBatchIdAndDisposition(
                        batch.getId(), Disposition.CORRECTED));

        assertEquals(batch.getUnchangedCount(),
                importRowRepository.countByBatchIdAndDisposition(
                        batch.getId(), Disposition.UNCHANGED));

        assertEquals(batch.getLeftOutCount(),
                importRowRepository.countByBatchIdAndDisposition(
                        batch.getId(), Disposition.LEFT_OUT));

        // Verify duplicate file protection
        ImportBatch secondBatch = importService.startImport(
                company.getId(), user.getId(), file);

        System.out.println("First batch ID: " + batch.getId());
        System.out.println("Second batch ID: " + secondBatch.getId());
        System.out.println("Second batch status: " + secondBatch.getStatus());

        assertEquals(batch.getId(), secondBatch.getId());
        assertEquals(ImportStatus.COMPLETE, secondBatch.getStatus());
        assertEquals(3,
                importRowRepository.countByBatchId(secondBatch.getId()));
    }
}
