package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.domain.CoverType;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns one raw export row into a canonical policy, a list of stated corrections, or a reason to leave it out.
 * Messages never repeat an insured name or a phone number.
 */
public final class PolicyRowNormalizer {

	private static final Pattern TWO_DIGIT_YEAR = Pattern.compile("^(\\d{1,2}[/-]\\d{1,2}[/-])(\\d{2})$");
	private static final DateTimeFormatter[] DATES = new DateTimeFormatter[] {
			DateTimeFormatter.ofPattern("uuuu-M-d").withResolverStyle(ResolverStyle.STRICT),
			DateTimeFormatter.ofPattern("d-M-uuuu").withResolverStyle(ResolverStyle.STRICT),
			DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT),
			DateTimeFormatter.ofPattern("uuuu/M/d").withResolverStyle(ResolverStyle.STRICT)
	};
	private static final Set<Integer> NCB_STEPS = Set.of(0, 20, 25, 35, 45, 50);
	private static final Map<String, String> BRANCHES = Map.of(
			"PUNE", "PNQ",
			"PUNE-1", "PNQ",
			"PUNE1", "PNQ",
			"PNQ", "PNQ",
			"KOLHAPUR", "KOP",
			"KOP", "KOP");

	private PolicyRowNormalizer() {
	}

	public record Draft(
			String policyNumber,
			String insuredName,
			String mobile,
			String registrationNumber,
			String makeModel,
			int manufactureYear,
			BigDecimal idv,
			CoverType coverType,
			LocalDate startDate,
			LocalDate endDate,
			String branchCode,
			Integer ncb,
			String addons,
			String fingerprint) {
	}

	public record NormalizedRow(
			boolean ok,
			String policyNumber,
			String rejectReason,
			List<String> corrections,
			Draft draft) {
	}

	public static NormalizedRow normalize(Map<String, String> raw, LocalDate today) {
		List<String> corrections = new ArrayList<>();
		String policyNumber = canonicalPolicyNumber(cell(raw, "POL_NO"), corrections);
		if (policyNumber == null) {
			return reject(null, "policy number is missing or too long");
		}
		String insured = tidy(cell(raw, "INSURED"));
		if (insured.isEmpty()) {
			return reject(policyNumber, "insured name is missing");
		}
		if (insured.length() > 200) {
			return reject(policyNumber, "insured name is too long");
		}
		if (!insured.equals(cell(raw, "INSURED"))) {
			corrections.add("insured name whitespace tidied");
		}
		String mobile = mobile(cell(raw, "MOBILE"), corrections);
		String registration = registration(cell(raw, "REG_NO"), corrections);
		if (registration == null) {
			return reject(policyNumber, "registration number cannot be read");
		}
		String make = tidy(cell(raw, "MAKE_MODEL"));
		if (make.length() > 200) {
			return reject(policyNumber, "vehicle description is too long");
		}
		if (!make.equals(cell(raw, "MAKE_MODEL")) && !make.isEmpty()) {
			corrections.add("vehicle description whitespace tidied");
		}
		Integer year = manufactureYear(cell(raw, "MFG_YR"), today, corrections);
		if (year == null) {
			return reject(policyNumber, manufactureYearProblem(cell(raw, "MFG_YR"), today));
		}
		CoverType cover = cover(cell(raw, "COVER"), corrections);
		if (cover == null) {
			return reject(policyNumber, "cover type is not recognised");
		}
		BigDecimal idv = idv(cell(raw, "IDV"), cover, corrections);
		if (idv == null) {
			return reject(policyNumber, idvProblem(cell(raw, "IDV"), cover));
		}
		LocalDate start = date(cell(raw, "START_DT"), "start date", corrections);
		if (start == null) {
			return reject(policyNumber, "start date could not be read");
		}
		LocalDate end = date(cell(raw, "END_DT"), "end date", corrections);
		if (end == null) {
			return reject(policyNumber, "end date could not be read");
		}
		if (end.isBefore(start)) {
			return reject(policyNumber, "cover ends before it starts");
		}
		String branch = branch(cell(raw, "BRANCH"), corrections);
		if (branch == null) {
			return reject(policyNumber, "branch is not one this release loads");
		}
		Integer ncb = ncb(cell(raw, "NCB"), corrections);
		String addons = addons(cell(raw, "ADDON"), corrections);
		Draft draft = new Draft(policyNumber, insured, mobile, registration, make.isEmpty() ? null : make,
				year, idv, cover, start, end, branch, ncb, addons, "");
		draft = new Draft(draft.policyNumber(), draft.insuredName(), draft.mobile(), draft.registrationNumber(),
				draft.makeModel(), draft.manufactureYear(), draft.idv(), draft.coverType(), draft.startDate(),
				draft.endDate(), draft.branchCode(), draft.ncb(), draft.addons(), fingerprint(draft));
		return new NormalizedRow(true, policyNumber, null, List.copyOf(corrections), draft);
	}

	private static NormalizedRow reject(String policyNumber, String reason) {
		return new NormalizedRow(false, policyNumber, reason, List.of(), null);
	}

	private static String cell(Map<String, String> raw, String name) {
		String value = raw.get(name);
		return value == null ? "" : value;
	}

	private static String tidy(String value) {
		return value.trim().replaceAll("\\s+", " ");
	}

	private static String canonicalPolicyNumber(String raw, List<String> corrections) {
		String compact = raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
		if (compact.isEmpty() || compact.length() > 64) {
			return null;
		}
		if (!compact.equals(raw.trim())) {
			corrections.add("policy number read as " + compact);
		}
		return compact;
	}

	private static String mobile(String raw, List<String> corrections) {
		String digits = raw.replaceAll("\\D", "");
		if (digits.isEmpty()) {
			return null;
		}
		if (digits.length() == 12 && digits.startsWith("91")) {
			digits = digits.substring(2);
		}
		if (digits.length() == 11 && digits.startsWith("0")) {
			digits = digits.substring(1);
		}
		if (digits.matches("[6-9]\\d{9}")) {
			if (!digits.equals(raw.trim())) {
				corrections.add("mobile stored as 10 digits");
			}
			return digits;
		}
		corrections.add("mobile could not be read and was left empty");
		return null;
	}

	private static String registration(String raw, List<String> corrections) {
		String compact = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
		if (compact.isEmpty() || (!compact.equals("NEW") && (compact.length() < 4 || compact.length() > 12))) {
			return null;
		}
		if (!compact.equals(raw.trim())) {
			corrections.add("registration number read as " + compact);
		}
		return compact;
	}

	private static Integer manufactureYear(String raw, LocalDate today, List<String> corrections) {
		String value = raw.trim();
		int year;
		if (value.matches("\\d{2}")) {
			int yy = Integer.parseInt(value);
			year = yy <= 69 ? 2000 + yy : 1900 + yy;
			corrections.add("manufacture year " + value + " read as " + year);
		} else if (value.matches("\\d{4}")) {
			year = Integer.parseInt(value);
		} else {
			return null;
		}
		if (year > today.getYear() || year < 1980) {
			return null;
		}
		return year;
	}

	private static String manufactureYearProblem(String raw, LocalDate today) {
		String value = raw.trim();
		if (value.matches("\\d{4}")) {
			int year = Integer.parseInt(value);
			if (year > today.getYear()) {
				return "manufacture year is in the future";
			}
			if (year < 1980) {
				return "manufacture year is not plausible";
			}
		}
		if (value.matches("\\d{2}")) {
			int yy = Integer.parseInt(value);
			int year = yy <= 69 ? 2000 + yy : 1900 + yy;
			if (year > today.getYear()) {
				return "manufacture year is in the future";
			}
		}
		return "manufacture year could not be read";
	}

	private static CoverType cover(String raw, List<String> corrections) {
		String key = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
		CoverType type = switch (key) {
			case "COMP", "COMPREHENSIVE" -> CoverType.COMPREHENSIVE;
			case "PKG", "PACKAGE" -> CoverType.COMPREHENSIVE;
			case "TP", "THIRDPARTY" -> CoverType.THIRD_PARTY;
			case "SAOD", "STANDALONEOD", "OD" -> CoverType.SAOD;
			default -> null;
		};
		if (type != null && !raw.trim().equals(type.name())) {
			corrections.add("cover " + raw.trim() + " read as " + type.name());
		}
		return type;
	}

	private static BigDecimal idv(String raw, CoverType cover, List<String> corrections) {
		String stripped = raw.trim().replace(",", "").replace(" ", "");
		if (stripped.isEmpty()) {
			if (cover == CoverType.THIRD_PARTY) {
				corrections.add("IDV blank on a third-party policy, stored as 0");
				return new BigDecimal("0.00");
			}
			return null;
		}
		try {
			BigDecimal parsed = new BigDecimal(stripped);
			if (parsed.scale() > 2 || parsed.signum() < 0) {
				return null;
			}
			if (parsed.signum() == 0 && cover != CoverType.THIRD_PARTY) {
				return null;
			}
			BigDecimal canonical = parsed.setScale(2);
			if (raw.contains(",")) {
				corrections.add("IDV read as " + canonical.toPlainString());
			}
			return canonical;
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private static String idvProblem(String raw, CoverType cover) {
		String stripped = raw.trim().replace(",", "").replace(" ", "");
		if (stripped.isEmpty() || "0".equals(stripped) || "0.00".equals(stripped)) {
			return "own-damage policy has no insured value";
		}
		try {
			BigDecimal parsed = new BigDecimal(stripped);
			if (parsed.scale() > 2) {
				return "IDV has more than 2 decimal places";
			}
			if (parsed.signum() < 0) {
				return "IDV is negative";
			}
			if (parsed.signum() == 0) {
				return "own-damage policy has no insured value";
			}
		} catch (NumberFormatException ex) {
			return "IDV could not be read";
		}
		return "IDV could not be read";
	}

	private static LocalDate date(String raw, String label, List<String> corrections) {
		String value = raw.trim();
		if (value.isEmpty()) {
			return null;
		}
		Matcher matcher = TWO_DIGIT_YEAR.matcher(value);
		String expanded = value;
		boolean twoDigit = false;
		if (matcher.matches()) {
			int yy = Integer.parseInt(matcher.group(2));
			int year = yy <= 69 ? 2000 + yy : 1900 + yy;
			expanded = matcher.group(1) + year;
			twoDigit = true;
		}
		for (DateTimeFormatter formatter : DATES) {
			try {
				LocalDate parsed = LocalDate.parse(expanded, formatter);
				if (twoDigit || !value.equals(parsed.toString())) {
					corrections.add(label + " read as " + parsed);
				}
				return parsed;
			} catch (DateTimeParseException ignored) {
				// try the next pattern
			}
		}
		return null;
	}

	private static String branch(String raw, List<String> corrections) {
		String key = raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
		String code = BRANCHES.get(key);
		if (code == null) {
			return null;
		}
		if (!key.equals(code)) {
			corrections.add("branch " + raw.trim() + " read as " + code);
		}
		return code;
	}

	private static Integer ncb(String raw, List<String> corrections) {
		String value = raw.trim();
		if (value.isEmpty()) {
			return null;
		}
		boolean percent = value.endsWith("%");
		String number = percent ? value.substring(0, value.length() - 1).trim() : value;
		try {
			int parsed = Integer.parseInt(number);
			if (!NCB_STEPS.contains(parsed)) {
				corrections.add("NCB is not a recognised step and was left empty");
				return null;
			}
			if (percent) {
				corrections.add("NCB percent sign removed");
			}
			return parsed;
		} catch (NumberFormatException ex) {
			corrections.add("NCB could not be read and was left empty");
			return null;
		}
	}

	private static String addons(String raw, List<String> corrections) {
		if (raw.trim().isEmpty()) {
			return "";
		}
		LinkedHashSet<String> codes = new LinkedHashSet<>();
		List<String> unknown = new ArrayList<>();
		boolean alias = false;
		boolean duplicate = false;
		for (String part : raw.split("[,+]")) {
			String token = part.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
			if (token.isEmpty()) {
				continue;
			}
			String mapped = switch (token) {
				case "ZD", "NILDEP", "ZERODEP", "NIL_DEPRECIATION", "ZERO_DEPRECIATION" -> "ZERO_DEPRECIATION";
				case "RSA", "ROADSIDEASSISTANCE", "ROADSIDE_ASSISTANCE" -> "RSA";
				case "ENG", "ENGINE", "ENGINEPROTECT", "ENGINE_PROTECT" -> "ENGINE";
				default -> null;
			};
			if (mapped == null) {
				unknown.add(token.chars().allMatch(Character::isDigit) && token.length() >= 8 ? "unreadable" : clip(token));
				continue;
			}
			if (!token.equals(mapped)) {
				alias = true;
			}
			if (!codes.add(mapped)) {
				duplicate = true;
			}
		}
		String stored = String.join(",", codes.stream().sorted().toList());
		if (alias || duplicate) {
			corrections.add("add-ons read as " + (stored.isEmpty() ? "none" : stored));
		}
		if (!unknown.isEmpty()) {
			corrections.add("unknown add-on ignored: " + String.join(", ", unknown));
		}
		return stored;
	}

	private static String clip(String token) {
		return token.length() <= 20 ? token : "unreadable";
	}

	private static String fingerprint(Draft draft) {
		String payload = String.join("|",
				draft.policyNumber(),
				draft.insuredName(),
				draft.mobile() == null ? "" : draft.mobile(),
				draft.registrationNumber(),
				draft.makeModel() == null ? "" : draft.makeModel(),
				Integer.toString(draft.manufactureYear()),
				draft.idv().toPlainString(),
				draft.coverType().name(),
				draft.startDate().toString(),
				draft.endDate().toString(),
				draft.branchCode(),
				draft.ncb() == null ? "" : draft.ncb().toString(),
				draft.addons());
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hash);
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
