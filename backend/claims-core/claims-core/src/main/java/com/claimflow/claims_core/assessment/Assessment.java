package com.claimflow.claims_core.assessment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "assessment")
public class Assessment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "claim_id", nullable = false)
	private Long claimId;

	@Column(name = "version_no", nullable = false)
	private int versionNo;

	@Column(name = "assessor_id", nullable = false)
	private Long assessorId;

	@Column(name = "zero_dep_applied", nullable = false)
	private boolean zeroDepApplied;

	@Column(name = "vehicle_age_label", nullable = false, length = 160)
	private String vehicleAgeLabel;

	@Column(name = "compulsory_excess", nullable = false, precision = 14, scale = 2)
	private BigDecimal compulsoryExcess;

	@Column(name = "voluntary_excess", nullable = false, precision = 14, scale = 2)
	private BigDecimal voluntaryExcess;

	@Column(name = "gross_claimed", nullable = false, precision = 14, scale = 2)
	private BigDecimal grossClaimed;

	@Column(nullable = false, precision = 16, scale = 6)
	private BigDecimal admissible;

	@Column(nullable = false, precision = 14, scale = 2)
	private BigDecimal payable;

	@Column(name = "repair_over_75", nullable = false)
	private boolean repairOver75;

	@Column(name = "payable_over_idv", nullable = false)
	private boolean payableOverIdv;

	@Column(nullable = false)
	private boolean stopped;

	@Column(nullable = false, columnDefinition = "text")
	private String explanation;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
}
