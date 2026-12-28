package com.claimflow.claims_core.claim;

import com.claimflow.claims_core.domain.SettlementMode;
import com.claimflow.claims_core.domain.Stage;
import com.claimflow.claims_core.domain.VehicleClass;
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
@Table(name = "claim")
public class Claim {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "branch_id", nullable = false)
	private Long branchId;

	@Column(name = "policy_id", nullable = false)
	private Long policyId;

	@Column(name = "claim_number", nullable = false, length = 40)
	private String claimNumber;

	@Column(name = "sequence_number", nullable = false)
	private int sequenceNumber;

	@Column(name = "financial_year", nullable = false, length = 9)
	private String financialYear;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 32)
	private Stage stage;

	@Column(name = "date_of_loss", nullable = false)
	private LocalDate dateOfLoss;

	@Column(name = "reported_on", nullable = false)
	private LocalDate reportedOn;

	@Column(name = "registration_number", nullable = false, length = 20)
	private String registrationNumber;

	@Enumerated(EnumType.STRING)
	@Column(name = "vehicle_class", nullable = false, length = 20)
	private VehicleClass vehicleClass;

	@Column(name = "engine_cc")
	private Integer engineCc;

	@Column(name = "voluntary_excess", nullable = false, precision = 14, scale = 2)
	private BigDecimal voluntaryExcess;

	@Column(name = "manager_note", length = 500)
	private String managerNote;

	@Column(name = "incident_note", nullable = false, length = 1000)
	private String incidentNote;

	@Column(name = "garage_name", length = 160)
	private String garageName;

	@Enumerated(EnumType.STRING)
	@Column(name = "settlement_mode", nullable = false, length = 20)
	private SettlementMode settlementMode;

	@Column(name = "assigned_surveyor_id")
	private Long assignedSurveyorId;

	@Column(name = "created_by", nullable = false)
	private Long createdBy;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
}
