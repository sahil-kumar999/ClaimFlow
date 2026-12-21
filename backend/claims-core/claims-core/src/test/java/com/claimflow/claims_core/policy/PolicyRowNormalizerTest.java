package com.claimflow.claims_core.policy;

import static org.assertj.core.api.Assertions.assertThat;

import com.claimflow.claims_core.domain.CoverType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PolicyRowNormalizerTest {

	@Test
	void normalizesValidRowAndComputesFingerprint() {
		Map<String, String> raw = new HashMap<>();
		raw.put("POL_NO", " SGI/PNQ/24/101816 ");
		raw.put("INSURED", "Rahul Patil");
		raw.put("MOBILE", "9876543210");
		raw.put("REG_NO", "mh12ab1234");
		raw.put("MAKE_MODEL", "Hyundai i20");
		raw.put("MFG_YR", "2022");
		raw.put("IDV", "500000");
		raw.put("COVER", "package");
		raw.put("START_DT", "2024-04-01");
		raw.put("END_DT", "2025-03-31");
		raw.put("NCB", "20");
		raw.put("ADDON", "zero dep");
		raw.put("BRANCH", "pnq");

		PolicyRowNormalizer.NormalizedRow nr = PolicyRowNormalizer.normalize(raw, LocalDate.of(2026, 1, 1));
		assertThat(nr.ok()).as(nr.rejectReason()).isTrue();
		assertThat(nr.draft().policyNumber()).isEqualTo("SGI/PNQ/24/101816");
		assertThat(nr.draft().registrationNumber()).isEqualTo("MH12AB1234");
		assertThat(nr.draft().branchCode()).isEqualTo("PNQ");
		assertThat(nr.draft().coverType()).isEqualTo(CoverType.COMPREHENSIVE);
		assertThat(nr.draft().idv()).isEqualByComparingTo(new BigDecimal("500000"));
		assertThat(nr.draft().fingerprint()).hasSize(64);
	}

	@Test
	void rejectsInvalidRow() {
		Map<String, String> raw = new HashMap<>();
		raw.put("POL_NO", "SGI/PNQ/24/1");
		raw.put("INSURED", "X");
		raw.put("REG_NO", "BAD");
		raw.put("MAKE_MODEL", "Car");
		raw.put("MFG_YR", "2022");
		raw.put("IDV", "-1");
		raw.put("COVER", "NOPE");
		raw.put("START_DT", "2025-04-01");
		raw.put("END_DT", "2024-03-31");
		raw.put("BRANCH", "PNQ");

		PolicyRowNormalizer.NormalizedRow nr = PolicyRowNormalizer.normalize(raw, LocalDate.of(2026, 1, 1));
		assertThat(nr.ok()).isFalse();
		assertThat(nr.rejectReason()).isNotBlank();
	}
}
