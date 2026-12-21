package com.claimflow.claims_core.assessment;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class RupeesInWords {

	private static final String[] BELOW_TWENTY = {
			"", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
			"eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"
	};
	private static final String[] TENS = {
			"", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
	};

	private RupeesInWords() {
	}

	public static String format(BigDecimal rupees) {
		long amount = rupees.setScale(0, RoundingMode.UNNECESSARY).longValueExact();
		if (amount == 0) {
			return "Rupees zero only";
		}
		if (amount < 0) {
			throw new IllegalArgumentException("negative amount");
		}
		return "Rupees " + words(amount) + " only";
	}

	private static String words(long amount) {
		StringBuilder text = new StringBuilder();
		appendGroup(text, amount / 10_000_000, "crore");
		amount %= 10_000_000;
		appendGroup(text, amount / 100_000, "lakh");
		amount %= 100_000;
		appendGroup(text, amount / 1_000, "thousand");
		amount %= 1_000;
		if (amount > 0) {
			if (!text.isEmpty()) {
				text.append(' ');
			}
			text.append(belowThousand((int) amount));
		}
		return text.toString();
	}

	private static void appendGroup(StringBuilder text, long value, String unit) {
		if (value <= 0) {
			return;
		}
		if (!text.isEmpty()) {
			text.append(' ');
		}
		text.append(belowThousand((int) value)).append(' ').append(unit);
	}

	private static String belowThousand(int value) {
		StringBuilder text = new StringBuilder();
		if (value >= 100) {
			text.append(BELOW_TWENTY[value / 100]).append(" hundred");
			value %= 100;
			if (value > 0) {
				text.append(' ');
			}
		}
		if (value >= 20) {
			text.append(TENS[value / 10]);
			if (value % 10 > 0) {
				text.append('-').append(BELOW_TWENTY[value % 10]);
			}
		} else if (value > 0) {
			text.append(BELOW_TWENTY[value]);
		}
		return text.toString();
	}
}
