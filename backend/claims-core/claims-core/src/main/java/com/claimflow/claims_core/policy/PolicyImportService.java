package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.common.ClaimFlowProperties;
import com.claimflow.claims_core.domain.Disposition;
import com.claimflow.claims_core.domain.ImportStatus;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PolicyImportService {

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
	public ImportBatch importCsv(long companyId, long actorUserId, MultipartFile file) throws IOException {
		if (file == null || file.isEmpty()) {
			throw ApiException.validation("CSV file is required.");
		}
		String fileName = file.getOriginalFilename() == null ? "upload.csv" : file.getOriginalFilename();
		byte[] bytes = file.getBytes();
		String sha = sha256(bytes);

		Path dir = Path.of(properties.getStorage().getImports()).toAbsolutePath().normalize();
		Files.createDirectories(dir);
		Path stored = dir.resolve(Instant.now().toEpochMilli() + "-" + sanitize(fileName));
		Files.write(stored, bytes);

		ImportBatch batch = new ImportBatch();
		batch.setCompanyId(companyId);
		batch.setFileName(fileName);
		batch.setFileSha256(sha);
		batch.setStoragePath(stored.toString());
		batch.setStatus(ImportStatus.RUNNING);
		batch.setStartedBy(actorUserId);
		batch.setCreatedAt(Instant.now());
		batch = batchRepository.save(batch);

		int total = 0, loaded = 0, corrected = 0, unchanged = 0, leftOut = 0;
		LocalDate today = LocalDate.now();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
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
				var branch = branchRepository.findByCompanyIdAndCode(companyId, draft.branchCode())
						.orElse(null);
				if (branch == null) {
					row.setDisposition(Disposition.LEFT_OUT);
					row.setDetail("branch not found for company: " + draft.branchCode());
					leftOut++;
					rowRepository.save(row);
					continue;
				}
				Policy existing = policyRepository.findByCompanyIdAndPolicyNumber(companyId, draft.policyNumber()).orElse(null);
				if (existing == null) {
					Policy p = toPolicy(companyId, branch.getId(), draft);
					policyRepository.save(p);
					row.setDisposition(nr.corrections().isEmpty() ? Disposition.LOADED : Disposition.CORRECTED);
					row.setDetail(nr.corrections().isEmpty() ? "loaded" : String.join("; ", nr.corrections()));
					if (nr.corrections().isEmpty()) loaded++; else corrected++;
				} else if (existing.getFingerprint().equals(draft.fingerprint())) {
					row.setDisposition(Disposition.UNCHANGED);
					row.setDetail("unchanged");
					unchanged++;
				} else {
					apply(existing, branch.getId(), draft);
					policyRepository.save(existing);
					row.setDisposition(Disposition.CORRECTED);
					row.setDetail(nr.corrections().isEmpty() ? "updated" : String.join("; ", nr.corrections()));
					corrected++;
				}
				rowRepository.save(row);
			}
		} catch (Exception e) {
			batch.setStatus(ImportStatus.FAILED);
			batch.setErrorMessage(safeMsg(e));
			batch.setFinishedAt(Instant.now());
			batchRepository.save(batch);
			throw e instanceof RuntimeException re ? re : new RuntimeException(e);
		}
		batch.setTotalRows(total);
		batch.setLoadedCount(loaded);
		batch.setCorrectedCount(corrected);
		batch.setUnchangedCount(unchanged);
		batch.setLeftOutCount(leftOut);
		batch.setStatus(ImportStatus.COMPLETE);
		batch.setFinishedAt(Instant.now());
		return batchRepository.save(batch);
	}

	@Transactional(readOnly = true)
	public List<ImportBatch> list(long companyId) {
		return batchRepository.findByCompanyIdOrderByIdDesc(companyId);
	}

	@Transactional(readOnly = true)
	public ImportBatch get(long companyId, long batchId) {
		return batchRepository.findByIdAndCompanyId(batchId, companyId).orElseThrow(ApiException::notFound);
	}

	@Transactional(readOnly = true)
	public List<ImportRow> rows(long companyId, long batchId) {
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
