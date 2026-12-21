package com.claimflow.claims_core.claim;

import java.time.LocalDate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ClaimNumbers {

	private final JdbcTemplate jdbc;

	public ClaimNumbers(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Next number for this company, branch and financial year.
	 * The update is in the caller's transaction, so a rolled-back registration does not leave a gap.
	 */
	public int next(long companyId, long branchId, String financialYear) {
		Integer value = jdbc.queryForObject("""
				INSERT INTO claim_number_seq (company_id, branch_id, financial_year, last_number)
				VALUES (?, ?, ?, 1)
				ON CONFLICT (company_id, branch_id, financial_year)
				DO UPDATE SET last_number = claim_number_seq.last_number + 1
				RETURNING last_number
				""", Integer.class, companyId, branchId, financialYear);
		if (value == null) {
			throw new IllegalStateException("claim number was not allocated");
		}
		return value;
	}

	/** Indian financial year of the day the number is issued, April to March. */
	public static String financialYear(LocalDate issuedOn) {
		int start = issuedOn.getMonthValue() >= 4 ? issuedOn.getYear() : issuedOn.getYear() - 1;
		return start + "-" + String.format("%02d", (start + 1) % 100);
	}

	public static String format(String branchCode, String financialYear, int sequence) {
		return branchCode + "/" + financialYear + "/" + String.format("%06d", sequence);
	}
}
