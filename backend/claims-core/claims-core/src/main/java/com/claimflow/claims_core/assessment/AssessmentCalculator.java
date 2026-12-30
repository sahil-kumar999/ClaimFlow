package com.claimflow.claims_core.assessment;

import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.common.MoneyRules;
import com.claimflow.claims_core.domain.LineType;
import com.claimflow.claims_core.domain.Material;
import com.claimflow.claims_core.domain.VehicleClass;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class AssessmentCalculator {

	private static final BigDecimal HUNDRED = new BigDecimal("100");
	private static final BigDecimal SEVENTY_FIVE = new BigDecimal("75");
	private static final BigDecimal TWENTY_FIVE = new BigDecimal("25");

	private AssessmentCalculator() {
	}

	public record LineInput(
			LineType lineType,
			String partName,
			Material material,
			BigDecimal claimed,
			BigDecimal paintMaterial,
			BigDecimal paintLabour,
			String remarks) {
	}

	public record LineResult(
			int lineNo,
			LineType lineType,
			String partName,
			Material material,
			BigDecimal claimed,
			BigDecimal depPercent,
			BigDecimal admissible,
			String remarks,
			String explanation) {
	}

	public record Result(
			List<LineResult> lines,
			BigDecimal grossClaimed,
			BigDecimal admissible,
			BigDecimal compulsoryExcess,
			BigDecimal voluntaryExcess,
			BigDecimal payable,
			boolean repairOver75,
			boolean payableOverIdv,
			boolean stopped,
			String vehicleAgeLabel,
			int metalPercent,
			String explanation) {
	}

	public static BigDecimal compulsoryExcess(VehicleClass vehicleClass, Integer engineCc) {
		if (vehicleClass == VehicleClass.TWO_WHEELER) {
			return new BigDecimal("100.00");
		}
		if (engineCc == null || engineCc <= 0) {
			throw ApiException.validation("Engine capacity is required for a car.");
		}
		return engineCc <= 1500 ? new BigDecimal("1000.00") : new BigDecimal("2000.00");
	}

	public static Result calculate(
			List<LineInput> inputs,
			VehicleClass vehicleClass,
			Integer engineCc,
			int manufactureYear,
			LocalDate dateOfLoss,
			BigDecimal idv,
			BigDecimal voluntaryExcess,
			boolean zeroDep,
			String zeroDepNote) {
		if (inputs == null || inputs.isEmpty() || inputs.size() > 40) {
			throw ApiException.validation("Enter between 1 and 40 assessment lines.");
		}
		BigDecimal compulsory = compulsoryExcess(vehicleClass, engineCc);
		if (voluntaryExcess == null || voluntaryExcess.signum() < 0) {
			throw ApiException.validation("Voluntary excess cannot be negative.");
		}
		voluntaryExcess = voluntaryExcess.setScale(2, RoundingMode.UNNECESSARY);

		List<LineResult> lines = new ArrayList<>();
		BigDecimal gross = BigDecimal.ZERO.setScale(2);
		BigDecimal admissible = BigDecimal.ZERO.setScale(MoneyRules.LINE_SCALE);
		int lineNo = 1;
		for (LineInput input : inputs) {
			if (input.partName() == null || input.partName().isBlank()) {
				throw ApiException.validation("Every line needs a part name.");
			}
			if (input.claimed() == null || input.claimed().signum() <= 0) {
				throw ApiException.validation("Claimed amount must be greater than zero.");
			}
			BigDecimal claimed = input.claimed().setScale(2, RoundingMode.UNNECESSARY);
			gross = gross.add(claimed);
			if (input.lineType() == LineType.PAINTING) {
				PaintingSplit split = splitPainting(input, claimed);
				int materialDep = zeroDep ? 0 : 50;
				BigDecimal materialAdmissible = applyPercent(split.material(), materialDep);
				BigDecimal labourAdmissible = applyPercent(split.labour(), 0);
				String basis = split.stated()
						? "The bill splits material and labour."
						: "The bill is not split, so 25 percent is taken as material and the rest as labour.";
				lines.add(line(lineNo++, LineType.PAINTING, input.partName() + " — material", null, split.material(),
						materialDep, materialAdmissible, input.remarks(),
						basis + " Painting material is depreciated at " + materialDep + " percent."));
				lines.add(line(lineNo++, LineType.PAINTING, input.partName() + " — labour", null, split.labour(),
						0, labourAdmissible, input.remarks(), "Painting labour is not depreciated."));
				admissible = admissible.add(materialAdmissible).add(labourAdmissible);
			} else if (input.lineType() == LineType.LABOUR) {
				BigDecimal kept = applyPercent(claimed, 0);
				lines.add(line(lineNo++, LineType.LABOUR, input.partName().trim(), null, claimed, 0, kept,
						input.remarks(), "Labour is not depreciated."));
				admissible = admissible.add(kept);
			} else if (input.lineType() == LineType.PART) {
				if (input.material() == null) {
					throw ApiException.validation("A part needs a material.");
				}
				int dep = Depreciation.partPercent(input.material(), manufactureYear, dateOfLoss, zeroDep);
				BigDecimal kept = applyPercent(claimed, dep);
				lines.add(line(lineNo++, LineType.PART, input.partName().trim(), input.material(), claimed, dep, kept,
						input.remarks(),
						input.material().name().toLowerCase() + " depreciation is " + dep + " percent."));
				admissible = admissible.add(kept);
			} else {
				throw ApiException.validation("Unknown line type.");
			}
		}

		BigDecimal net = admissible.subtract(compulsory).subtract(voluntaryExcess);
		boolean excessWipedTheTotal = net.signum() < 0;
		if (excessWipedTheTotal) {
			net = BigDecimal.ZERO.setScale(MoneyRules.LINE_SCALE);
		}
		BigDecimal payable = MoneyRules.rupees(net);
		BigDecimal threshold = idv.multiply(SEVENTY_FIVE).divide(HUNDRED, 2, MoneyRules.ROUNDING);
		boolean repairOver75 = gross.compareTo(threshold) > 0;
		boolean payableOverIdv = payable.compareTo(idv) > 0;
		boolean stopped = repairOver75 || payableOverIdv;
		int metal = Depreciation.metalPercent(manufactureYear, dateOfLoss);
		String age = Depreciation.ageLabel(manufactureYear, dateOfLoss);

		StringBuilder text = new StringBuilder();
		text.append("Vehicle age: ").append(age).append(". Metal depreciation for this age is ").append(metal)
				.append(" percent.\n");
		text.append(zeroDepNote).append('\n');
		for (LineResult line : lines) {
			text.append(line.lineNo()).append(". ").append(line.partName());
			if (line.material() != null) {
				text.append(" (").append(line.material().name().toLowerCase()).append(')');
			}
			text.append(": claimed ").append(line.claimed().toPlainString())
					.append(", depreciation ").append(line.depPercent().toPlainString())
					.append("%, admissible ").append(line.admissible().toPlainString()).append(". ")
					.append(line.explanation()).append('\n');
		}
		text.append("Admissible total ").append(admissible.toPlainString()).append('\n');
		text.append("Less compulsory excess ").append(compulsory.toPlainString()).append(" (")
				.append(excessReason(vehicleClass, engineCc)).append(")\n");
		text.append("Less voluntary excess ").append(voluntaryExcess.toPlainString()).append('\n');
		if (excessWipedTheTotal) {
			text.append("Excess is more than the admissible amount, so the net is zero.\n");
		} else {
			text.append("Net before rounding ").append(net.toPlainString()).append('\n');
		}
		text.append("Rounded half-up to the nearest rupee: ").append(payable.setScale(0).toPlainString()).append('\n');
		text.append(MoneyRules.DESCRIPTION).append('\n');
		if (repairOver75) {
			text.append("Stopped: repair ").append(gross.toPlainString())
					.append(" exceeds 75 percent of the insured value (")
					.append(threshold.toPlainString()).append("). Total-loss claims are out of scope.\n");
		}
		if (payableOverIdv) {
			text.append("Stopped: the amount payable is above the insured value of ")
					.append(idv.toPlainString()).append(".\n");
		}
		if (!stopped) {
			text.append("Amount payable is Rs ").append(payable.setScale(0).toPlainString()).append(". ")
					.append(RupeesInWords.format(payable)).append('\n');
		}
		return new Result(List.copyOf(lines), gross, admissible, compulsory, voluntaryExcess, payable,
				repairOver75, payableOverIdv, stopped, age, metal, text.toString().strip());
	}

	private static LineResult line(int lineNo, LineType type, String name, Material material, BigDecimal claimed,
			int dep, BigDecimal admissible, String remarks, String explanation) {
		return new LineResult(lineNo, type, name, material, claimed.setScale(2),
				new BigDecimal(dep).setScale(2), admissible, blankToNull(remarks), explanation);
	}

	private static BigDecimal applyPercent(BigDecimal claimed, int depreciationPercent) {
		BigDecimal keep = BigDecimal.valueOf(100L - depreciationPercent);
		return claimed.multiply(keep).divide(HUNDRED, MoneyRules.LINE_SCALE, MoneyRules.ROUNDING);
	}

	private static PaintingSplit splitPainting(LineInput input, BigDecimal claimed) {
		boolean materialSet = input.paintMaterial() != null;
		boolean labourSet = input.paintLabour() != null;
		if (materialSet != labourSet) {
			throw ApiException.validation("Painting material and painting labour must both be entered, or neither.");
		}
		if (materialSet) {
			BigDecimal material = input.paintMaterial().setScale(2, RoundingMode.UNNECESSARY);
			BigDecimal labour = input.paintLabour().setScale(2, RoundingMode.UNNECESSARY);
			if (material.signum() < 0 || labour.signum() < 0 || material.add(labour).compareTo(claimed) != 0) {
				throw ApiException.validation("Painting material and labour must add up to the painting bill.");
			}
			return new PaintingSplit(material.setScale(MoneyRules.LINE_SCALE), labour.setScale(MoneyRules.LINE_SCALE), true);
		}
		BigDecimal material = claimed.multiply(TWENTY_FIVE).divide(HUNDRED, MoneyRules.LINE_SCALE, MoneyRules.ROUNDING);
		BigDecimal labour = claimed.setScale(MoneyRules.LINE_SCALE).subtract(material);
		return new PaintingSplit(material, labour, false);
	}

	private static String excessReason(VehicleClass vehicleClass, Integer engineCc) {
		if (vehicleClass == VehicleClass.TWO_WHEELER) {
			return "two-wheeler";
		}
		return engineCc <= 1500 ? "car up to 1500 cc" : "car above 1500 cc";
	}

	private static String blankToNull(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		return value.trim();
	}

	private record PaintingSplit(BigDecimal material, BigDecimal labour, boolean stated) {
	}
}
