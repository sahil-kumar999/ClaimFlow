package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.domain.CoverType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "policy")
public class Policy {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "branch_id", nullable = false)
	private Long branchId;

	@Column(name = "policy_number", nullable = false, length = 64)
	private String policyNumber;

	@Column(name = "insured_name", nullable = false, length = 200)
	private String insuredName;

	@Column(length = 15)
	private String mobile;

	@Column(name = "registration_number", nullable = false, length = 20)
	private String registrationNumber;

	@Column(name = "make_model", length = 200)
	private String makeModel;

	@Column(name = "manufacture_year", nullable = false)
	private int manufactureYear;

	@Column(nullable = false, precision = 14, scale = 2)
	private BigDecimal idv;

	@Enumerated(EnumType.STRING)
	@Column(name = "cover_type", nullable = false, length = 32)
	private CoverType coverType;

	@Column(name = "start_date", nullable = false)
	private LocalDate startDate;

	@Column(name = "end_date", nullable = false)
	private LocalDate endDate;

	private Integer ncb;

	@Column(nullable = false, length = 200)
	private String addons;

	@Column(nullable = false, length = 64)
	private String fingerprint;

	@Column(name = "loaded_at", nullable = false)
	private Instant loadedAt;
}
