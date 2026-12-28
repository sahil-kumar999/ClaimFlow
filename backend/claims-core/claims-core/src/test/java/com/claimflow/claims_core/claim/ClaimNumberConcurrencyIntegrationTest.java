package com.claimflow.claims_core.claim;

import static org.assertj.core.api.Assertions.assertThat;

import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.catalog.Branch;
import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.catalog.Company;
import com.claimflow.claims_core.catalog.CompanyRepository;
import com.claimflow.claims_core.domain.CoverType;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.domain.SettlementMode;
import com.claimflow.claims_core.domain.VehicleClass;
import com.claimflow.claims_core.policy.Policy;
import com.claimflow.claims_core.policy.PolicyRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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
class ClaimNumberConcurrencyIntegrationTest {

	@Container
	@ServiceConnection
	static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

	@Autowired ClaimService claimService;
	@Autowired CompanyRepository companyRepository;
	@Autowired BranchRepository branchRepository;
	@Autowired AppUserRepository appUserRepository;
	@Autowired PolicyRepository policyRepository;

	@Test
	void twentyParallelRegistrationsGetConsecutiveNumbersWithoutGaps() throws Exception {
		Company company = companyRepository.findAll().stream().filter(c -> "SGI".equals(c.getCode())).findFirst().orElseThrow();
		Branch branch = branchRepository.findByCompanyIdAndCode(company.getId(), "PNQ").orElseGet(() -> {
			Branch b = new Branch();
			b.setCompanyId(company.getId());
			b.setCode("PNQ");
			b.setName("Pune");
			return branchRepository.save(b);
		});
		AppUser user = appUserRepository.findByUsername("claim-admin").orElseGet(() -> {
			AppUser u = new AppUser();
			u.setCompanyId(company.getId());
			u.setUsername("claim-admin");
			u.setPasswordHash("test");
			u.setFullName("Claim Admin");
			u.setRole(Role.ADMIN);
			u.setActive(true);
			return appUserRepository.save(u);
		});
		Policy policy = new Policy();
		policy.setCompanyId(company.getId());
		policy.setBranchId(branch.getId());
		policy.setPolicyNumber("SGI/PNQ/26/990001");
		policy.setInsuredName("Parallel Test");
		policy.setMobile("9999999999");
		policy.setRegistrationNumber("MH12ZZ9999");
		policy.setMakeModel("Test Car");
		policy.setManufactureYear(2024);
		policy.setIdv(new BigDecimal("500000.00"));
		policy.setCoverType(CoverType.COMPREHENSIVE);
		policy.setStartDate(LocalDate.of(2026, 4, 1));
		policy.setEndDate(LocalDate.of(2027, 3, 31));
		policy.setNcb(20);
		policy.setAddons("");
		policy.setFingerprint("fp-parallel-" + System.nanoTime());
		policy.setLoadedAt(Instant.now());
		policy = policyRepository.save(policy);

		int total = 20;
		ExecutorService pool = Executors.newFixedThreadPool(total);
		CountDownLatch ready = new CountDownLatch(total);
		CountDownLatch start = new CountDownLatch(1);
		List<Callable<String>> tasks = new ArrayList<>();
		final long policyId = policy.getId();
		final long companyId = company.getId();
		final String username = user.getUsername();

		for (int i = 0; i < total; i++) {
			final int idx = i;
			tasks.add(() -> {
				ready.countDown();
				start.await(10, TimeUnit.SECONDS);
				var auth = new UsernamePasswordAuthenticationToken(username, "n/a",
						List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
				SecurityContextHolder.getContext().setAuthentication(auth);
				try {
					Claim claim = claimService.register(new RegisterClaimRequest(
							companyId,
							policyId,
							LocalDate.of(2026, 5, 10),
							LocalDate.of(2026, 5, 11),
							"MH12ZZ9999",
							VehicleClass.CAR,
							1200,
							BigDecimal.ZERO,
							null,
							"Parallel registration " + idx,
							null,
							SettlementMode.CASHLESS));
					return claim.getClaimNumber();
				} finally {
					SecurityContextHolder.clearContext();
				}
			});
		}

		List<Future<String>> futures = new ArrayList<>();
		for (Callable<String> task : tasks) {
			futures.add(pool.submit(task));
		}
		assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
		start.countDown();

		List<String> numbers = new ArrayList<>();
		for (Future<String> f : futures) {
			numbers.add(f.get(30, TimeUnit.SECONDS));
		}
		pool.shutdown();
		assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

		assertThat(numbers).hasSize(total);
		assertThat(numbers).doesNotHaveDuplicates();

		List<Integer> seqs = numbers.stream()
				.map(n -> Integer.parseInt(n.substring(n.lastIndexOf('/') + 1)))
				.sorted()
				.toList();
		assertThat(seqs).hasSize(total);
		assertThat(seqs.get(0)).isEqualTo(1);
		assertThat(seqs.get(total - 1)).isEqualTo(total);
		for (int i = 0; i < total; i++) {
			assertThat(seqs.get(i)).isEqualTo(i + 1);
		}
		assertThat(numbers).allMatch(n -> n.startsWith("PNQ/2026-27/"));
	}
}

