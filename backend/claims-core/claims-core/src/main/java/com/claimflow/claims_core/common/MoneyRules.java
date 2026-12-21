package com.claimflow.claims_core.common;

import com.claimflow.claims_core.common.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The one rounding rule for Release 1.0.
 * Line amounts stay at six decimal places. Excess is deducted once.
 * The net is rounded to the nearest rupee, half up. Lines are not rounded to a rupee.
 * Amounts are BigDecimal, never floating point.
 */
public final class MoneyRules {

	public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
	public static final int LINE_SCALE = 6;

	public static final String DESCRIPTION =
			"Each line is worked out to six decimal places. Depreciation is a percent of the claimed amount. "
					+ "Labour is not depreciated. Compulsory and voluntary excess are deducted once from the total. "
					+ "The net is then rounded to the nearest rupee, half up: a remainder of exactly half a rupee rounds up. "
					+ "No line is rounded to a rupee.";

	private MoneyRules() {
	}

	public static BigDecimal rupees(BigDecimal net) {
		if (net.signum() < 0) {
			net = BigDecimal.ZERO;
		}
		return net.setScale(0, ROUNDING).setScale(2, ROUNDING);
	}

	public static BigDecimal parse(String raw, String label, boolean allowZero) {
		if (raw == null || raw.isBlank()) {
			if (allowZero) {
				return BigDecimal.ZERO.setScale(2);
			}
			throw ApiException.validation(label + " is required.");
		}
		String cleaned = raw.trim().replace(",", "");
		BigDecimal value;
		try {
			value = new BigDecimal(cleaned);
		} catch (NumberFormatException ex) {
			throw ApiException.validation(label + " is not a valid amount.");
		}
		if (value.scale() > 2) {
			throw ApiException.validation(label + " cannot have more than 2 decimal places.");
		}
		if (value.signum() < 0 || (!allowZero && value.signum() == 0)) {
			throw ApiException.validation(label + " must be greater than zero.");
		}
		return value.setScale(2);
	}

	public static String plain(BigDecimal value, int scale) {
		return value.setScale(scale, ROUNDING).toPlainString();
	}
}
