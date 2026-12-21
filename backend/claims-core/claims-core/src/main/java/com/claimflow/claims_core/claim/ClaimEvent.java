package com.claimflow.claims_core.claim;

import com.claimflow.claims_core.domain.EventType;
import com.claimflow.claims_core.domain.Stage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "claim_event")
public class ClaimEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "claim_id", nullable = false)
	private Long claimId;

	@Enumerated(EnumType.STRING)
	@Column(name = "event_type", nullable = false, length = 24)
	private EventType eventType;

	@Enumerated(EnumType.STRING)
	@Column(name = "from_stage", length = 32)
	private Stage fromStage;

	@Enumerated(EnumType.STRING)
	@Column(name = "to_stage", length = 32)
	private Stage toStage;

	@Column(nullable = false, length = 500)
	private String summary;

	@Column(name = "actor_id", nullable = false)
	private Long actorId;

	@Column(name = "branch_id", nullable = false)
	private Long branchId;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
}
