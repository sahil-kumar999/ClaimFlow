package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.domain.Disposition;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "import_row")
public class ImportRow {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "batch_id", nullable = false)
	private Long batchId;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "row_number", nullable = false)
	private int rowNumber;

	@Column(name = "policy_number", length = 64)
	private String policyNumber;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private Disposition disposition;

	@Column(nullable = false, length = 800)
	private String detail;
}
