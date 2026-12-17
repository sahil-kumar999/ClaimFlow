package com.claimflow.claims_core.document;

import com.claimflow.claims_core.domain.DocType;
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
@Table(name = "claim_document")
public class ClaimDocument {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "claim_id", nullable = false)
	private Long claimId;

	@Enumerated(EnumType.STRING)
	@Column(name = "doc_type", nullable = false, length = 40)
	private DocType docType;

	@Column(name = "detected_type", nullable = false, length = 80)
	private String detectedType;

	@Column(name = "byte_size", nullable = false)
	private long byteSize;

	@Column(name = "storage_key", nullable = false, length = 80)
	private String storageKey;

	@Column(name = "uploaded_by", nullable = false)
	private Long uploadedBy;

	@Column(name = "uploaded_at", nullable = false)
	private Instant uploadedAt;
}
