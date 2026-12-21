package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.domain.ImportStatus;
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
@Table(name = "import_batch")
public class ImportBatch {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "file_name", nullable = false, length = 255)
	private String fileName;

	@Column(name = "file_sha256", nullable = false, length = 64)
	private String fileSha256;

	@Column(name = "storage_path", nullable = false, length = 400)
	private String storagePath;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ImportStatus status;

	@Column(name = "total_rows", nullable = false)
	private int totalRows;

	@Column(name = "loaded_count", nullable = false)
	private int loadedCount;

	@Column(name = "corrected_count", nullable = false)
	private int correctedCount;

	@Column(name = "unchanged_count", nullable = false)
	private int unchangedCount;

	@Column(name = "left_out_count", nullable = false)
	private int leftOutCount;

	@Column(name = "error_message", length = 500)
	private String errorMessage;

	@Column(name = "started_by", nullable = false)
	private Long startedBy;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "finished_at")
	private Instant finishedAt;
}
