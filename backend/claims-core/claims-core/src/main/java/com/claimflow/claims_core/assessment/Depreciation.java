package com.claimflow.claims_core.assessment;

import com.claimflow.claims_core.domain.Material;
import java.time.LocalDate;
import java.time.Period;

/**
 * Section 11 of the Sahyadri BRD.
 * Vehicle age is counted from 1 January of the year of manufacture to the date of loss.
 * A boundary day belongs to the band it completes: the day the vehicle turns one year old is still "up to 1 year".
 */
public final class Depreciation {

	private Depreciation() {
	}

	public static int metalPercent(int manufactureYear, LocalDate dateOfLoss) {
		LocalDate anchor = LocalDate.of(manufactureYear, 1, 1);
		if (!dateOfLoss.isAfter(anchor.plusMonths(6))) {
			return 0;
		}
		if (!dateOfLoss.isAfter(anchor.plusYears(1))) {
			return 5;
		}
		if (!dateOfLoss.isAfter(anchor.plusYears(2))) {
			return 10;
		}
		if (!dateOfLoss.isAfter(anchor.plusYears(3))) {
			return 15;
		}
		if (!dateOfLoss.isAfter(anchor.plusYears(4))) {
			return 25;
		}
		if (!dateOfLoss.isAfter(anchor.plusYears(5))) {
			return 35;
		}
		if (!dateOfLoss.isAfter(anchor.plusYears(10))) {
			return 40;
		}
		return 50;
	}

	public static int partPercent(Material material, int manufactureYear, LocalDate dateOfLoss, boolean zeroDep) {
		if (zeroDep) {
			return 0;
		}
		return switch (material) {
			case GLASS -> 0;
			case FIBRE -> 30;
			case METAL -> metalPercent(manufactureYear, dateOfLoss);
			case PLASTIC, RUBBER, NYLON, BATTERY -> 50;
		};
	}

	public static String ageLabel(int manufactureYear, LocalDate dateOfLoss) {
		LocalDate anchor = LocalDate.of(manufactureYear, 1, 1);
		if (dateOfLoss.isBefore(anchor)) {
			return "date of loss is before 1 January " + manufactureYear;
		}
		Period period = Period.between(anchor, dateOfLoss);
		return period.getYears() + " years " + period.getMonths() + " months " + period.getDays()
				+ " days from 1 January " + manufactureYear;
	}
}
