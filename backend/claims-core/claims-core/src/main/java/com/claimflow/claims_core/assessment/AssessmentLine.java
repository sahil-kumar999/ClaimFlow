package com.claimflow.claims_core.assessment;

import com.claimflow.claims_core.domain.LineType;
import com.claimflow.claims_core.domain.Material;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "assessment_line")
public class AssessmentLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "assessment_id", nullable = false)
	private Long assessmentId;

	@Column(name = "line_no", nullable = false)
	private int lineNo;

	@Enumerated(EnumType.STRING)
	@Column(name = "line_type", nullable = false, length = 16)
	private LineType lineType;

	@Column(name = "part_name", nullable = false, length = 160)
	private String partName;

	@Enumerated(EnumType.STRING)
	@Column(length = 16)
	private Material material;

	@Column(nullable = false, precision = 14, scale = 2)
	private BigDecimal claimed;

	@Column(name = "dep_percent", nullable = false, precision = 5, scale = 2)
	private BigDecimal depPercent;

	@Column(nullable = false, precision = 16, scale = 6)
	private BigDecimal admissible;

	@Column(length = 240)
	private String remarks;

	@Column(nullable = false, length = 500)
	private String explanation;
}
