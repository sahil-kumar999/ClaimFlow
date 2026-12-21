package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.common.ClaimFlowProperties;
import com.claimflow.claims_core.domain.Disposition;
import com.claimflow.claims_core.domain.ImportStatus;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PolicyImportService {

	private static final Logger log = LoggerFactory.getLogger(PolicyImportService.class);

	private final PolicyRepository policyRepository;
	private final ImportBatchRepository batchRepository;
	private final ImportRowRepository rowRepository;
	private final BranchRepository branchRepository;
	private final ClaimFlowProperties properties;

	public PolicyImportService(PolicyRepository policyRepository, ImportBatchRepository batchRepository,
			ImportRowRepository rowRepository, BranchRepository branchRepository, ClaimFlowProperties properties) {
		this.policyRepository = policyRepository;
		this.batchRepository = batchRepository;
		this.rowRepository = rowRepository;
		this.branchRepository = branchRepository;
		this.properties = properties;
	}

	@Transactional
	public ImportBatch startImport(long companyId, long actorUserId, MultipartFile file) throws IOException {
		if (file == null || file.isEmpty()) {
			throw ApiException.validation("CSV file is required.");
		}
		String fileName = file.getOriginalFilename() == null ? "upload.csv" : file.getOriginalFilename();
		byte[] bytes = file.getBytes();
		String sha = sha256(bytes);

		var completed = batchRepository.findTopByCompanyIdAndFileSha256AndStatusOrderByIdDesc(companyId, sha, ImportStatus.COMPLETE);
		if (completed.isPresent()) {
			log.info("Policy import skipped: identical file already imported (companyId={}, sha={}, batchId={})", companyId, sha, completed.get().getId());
			return completed.get();
		}
		var latest = batchRepository.findTopByCompanyIdAndFileSha256OrderByIdDesc(companyId, sha);
		if (latest.isPresent() && (latest.get().getStatus() == ImportStatus.PENDING || latest.get().getStatus() == ImportStatus.RUNNING)) {
			log.info("Policy import skipped: identical file is already being processed (companyId={}, sha={}, batchId={})", companyId, sha, latest.get().getId());
			return latest.get();
		}

		Path dir = Path.of(properties.getStorage().getImports()).toAbsolutePath().normalize();
		Files.createDirectories(dir);
		Path stored = dir.resolve(Instant.now().toEpochMilli() + "-" + sanitize(fileName));
		Files.write(stored, bytes);

		ImportBatch batch = new ImportBatch();
		batch.setCompanyId(companyId);
		batch.setFileName(fileName);
		batch.setFileSha256(sha);
		batch.setStoragePath(stored.toString());
		batch.setStatus(ImportStatus.PENDING);
		batch.setStartedBy(actorUserId);
		batch.setCreatedAt(Instant.now());
		return batchRepository.save(batch);
	}

	public void processImport(long batchId) {
		ImportBatch batch = batchRepository.findById(batchId).orElse(null);
		if (batch == null) return;
		markRunning(batchId);

		int total = 0, loaded = 0, corrected = 0, unchanged = 0, leftOut = 0;
		LocalDate today = LocalDate.now();
		try (BufferedReader reader = Files.newBufferedReader(Path.of(batch.getStoragePath()), StandardCharsets.UTF_8);
				CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setTrim(true).build().parse(reader)) {
			for (CSVRecord record : parser) {
				total++;
				Map<String, String> raw = new LinkedHashMap<>();
				for (String h : parser.getHeaderNames()) {
					raw.put(h, record.isMapped(h) ? record.get(h) : "");
				}
				PolicyRowNormalizer.NormalizedRow nr = PolicyRowNormalizer.normalize(raw, today);
				ImportRow row = new ImportRow();
				row.setBatchId(batch.getId());
				row.setCompanyId(batch.getCompanyId());
				row.setRowNumber((int) record.getRecordNumber());
				row.setPolicyNumber(nr.policyNumber());
				if (!nr.ok()) {
					row.setDisposition(Disposition.LEFT_OUT);
					row.setDetail(nr.rejectReason());
					leftOut++;
					rowRepository.save(row);
					continue;
				}
				var draft = nr.draft();
				var branch = branchRepository.findByCompanyIdAndCode(batch.getCompanyId(), draft.branchCode()).orElse(null);
				if (branch == null) {
					row.setDisposition(Disposition.LEFT_OUT);
					row.setDetail("branch not found for company: " + draft.branchCode());
					leftOut++;
					rowRepository.save(row);
					continue;
				}
				Policy existingPolicy = policyRepository.findByCompanyIdAndPolicyNumber(batch.getCompanyId(), draft.policyNumber()).orElse(null);
				if (existingPolicy == null) {
					Policy p = toPolicy(batch.getCompanyId(), branch.getId(), draft);
					policyRepository.save(p);
					row.setDisposition(nr.corrections().isEmpty() ? Disposition.LOADED : Disposition.CORRECTED);
					row.setDetail(nr.corrections().isEmpty() ? "loaded" : String.join("; ", nr.corrections()));
					if (nr.corrections().isEmpty()) loaded++; else corrected++;
				} else if (existingPolicy.getFingerprint().equals(draft.fingerprint())) {
					row.setDisposition(Disposition.UNCHANGED);
					row.setDetail("unchanged");
					unchanged++;
				} else {
					apply(existingPolicy, branch.getId(), draft);
					policyRepository.save(existingPolicy);
					row.setDisposition(Disposition.CORRECTED);
					row.setDetail(nr.corrections().isEmpty() ? "updated" : String.join("; ", nr.corrections()));
					corrected++;
				}
				rowRepository.save(row);
			}
			markComplete(batchId, total, loaded, corrected, unchanged, leftOut);
			log.info("Policy import completed batchId={} total={} loaded={} corrected={} unchanged={} leftOut={}", batchId, total, loaded, corrected, unchanged, leftOut);
		} catch (Exception e) {
			log.error("Policy import failed batchId={}", batchId, e);
			markFailed(batchId, total, loaded, corrected, unchanged, leftOut, safeMsg(e));
		}
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void markRunning(long batchId) {
		ImportBatch batch = batchRepository.findById(batchId).orElseThrow();
		batch.setStatus(ImportStatus.RUNNING);
		batch.setErrorMessage(null);
		batchRepository.save(batch);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void markComplete(long batchId, int total, int loaded, int corrected, int unchanged, int leftOut) {
		ImportBatch batch = batchRepository.findById(batchId).orElseThrow();
		batch.setTotalRows(total);
		batch.setLoadedCount(loaded);
		batch.setCorrectedCount(corrected);
		batch.setUnchangedCount(unchanged);
		batch.setLeftOutCount(leftOut);
		batch.setStatus(ImportStatus.COMPLETE);
		batch.setFinishedAt(Instant.now());
		batchRepository.save(batch);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void markFailed(long batchId, int total, int loaded, int corrected, int unchanged, int leftOut, String error) {
		ImportBatch batch = batchRepository.findById(batchId).orElseThrow();
		batch.setStatus(ImportStatus.FAILED);
		batch.setErrorMessage(error);
		batch.setFinishedAt(Instant.now());
		batch.setTotalRows(total);
		batch.setLoadedCount(loaded);
		batch.setCorrectedCount(corrected);
		batch.setUnchangedCount(unchanged);
		batch.setLeftOutCount(leftOut);
		batchRepository.save(batch);
	}

	@Transactional(readOnly = true)
	public java.util.List<ImportBatch> list(long companyId) {
		return batchRepository.findByCompanyIdOrderByIdDesc(companyId);
	}

	@Transactional(readOnly = true)
	public ImportBatch get(long companyId, long batchId) {
		return batchRepository.findByIdAndCompanyId(batchId, companyId).orElseThrow(ApiException::notFound);
	}

	@Transactional(readOnly = true)
	public java.util.List<ImportRow> rows(long companyId, long batchId) {
		get(companyId, batchId);
		return rowRepository.findByBatchIdOrderByRowNumber(batchId, org.springframework.data.domain.Pageable.unpaged()).getContent();
	}

	private Policy toPolicy(long companyId, long branchId, PolicyRowNormalizer.Draft d) {
		Policy p = new Policy();
		p.setCompanyId(companyId);
		apply(p, branchId, d);
		p.setPolicyNumber(d.policyNumber());
		return p;
	}

	private void apply(Policy p, long branchId, PolicyRowNormalizer.Draft d) {
		p.setBranchId(branchId);
		p.setPolicyNumber(d.policyNumber());
		p.setInsuredName(d.insuredName());
		p.setMobile(d.mobile());
		p.setRegistrationNumber(d.registrationNumber());
		p.setMakeModel(d.makeModel());
		p.setManufactureYear(d.manufactureYear());
		p.setIdv(d.idv());
		p.setCoverType(d.coverType());
		p.setStartDate(d.startDate());
		p.setEndDate(d.endDate());
		p.setNcb(d.ncb());
		p.setAddons(d.addons() == null ? "" : d.addons());
		p.setFingerprint(d.fingerprint());
		p.setLoadedAt(Instant.now());
	}

	private static String sha256(byte[] bytes) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(md.digest(bytes));
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	private static String sanitize(String name) {
		return name.replaceAll("[^A-Za-z0-9._-]", "_");
	}

	private static String safeMsg(Exception e) {
		String m = e.getMessage();
		if (m == null) return "Import failed";
		return m.length() > 500 ? m.substring(0, 500) : m;
	}
}
