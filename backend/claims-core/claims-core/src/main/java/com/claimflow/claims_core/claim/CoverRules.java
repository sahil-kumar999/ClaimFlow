package com.claimflow.claims_core.claim;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class CoverRules {

	private CoverRules() {
	}

	/** Cover runs from the start date through the end date, both inclusive. */
	public static boolean inForce(LocalDate start, LocalDate end, LocalDate loss) {
		return !loss.isBefore(start) && !loss.isAfter(end);
	}

	/** A report more than 7 days after the loss is late. Day 7 itself is still in time. */
	public static boolean late(LocalDate loss, LocalDate reported) {
		return ChronoUnit.DAYS.between(loss, reported) > 7;
	}
}
