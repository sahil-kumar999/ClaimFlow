package com.claimflow.claims_core.assessment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.claimflow.claims_core.assessment.AssessmentCalculator.LineInput;
import com.claimflow.claims_core.assessment.AssessmentCalculator.Result;
import com.claimflow.claims_core.domain.LineType;
import com.claimflow.claims_core.domain.Material;
import com.claimflow.claims_core.domain.VehicleClass;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class AssessmentCalculatorTest {

    private static BigDecimal rs(String amount) {
        return new BigDecimal(amount);
    }

    private static LineInput part(String name, Material material, String claimed) {
        return new LineInput(LineType.PART, name, material, rs(claimed), null, null, null);
    }

    private static LineInput labour(String name, String claimed) {
        return new LineInput(LineType.LABOUR, name, null, rs(claimed), null, null, null);
    }

    private static LineInput painting(String name, String claimed) {
        return new LineInput(LineType.PAINTING, name, null, rs(claimed), null, null, null);
    }

    // Compare amounts by value, so 23980 and 23980.00 are treated as equal
    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, rs(expected).compareTo(actual), "Expected " + expected + " but was " + actual);
    }

    @Test
    void case1SampleSheetFromTheBrdMatchesTheHandCalculation() {
        Result result = AssessmentCalculator.calculate(
                List.of(
                        part("Front bumper", Material.PLASTIC, "6400"),
                        part("Bonnet", Material.METAL, "11800"),
                        part("Windscreen", Material.GLASS, "7250"),
                        labour("Labour", "4500")),
                VehicleClass.CAR, 1197, 2023, LocalDate.of(2025, 9, 15),
                rs("450000"), BigDecimal.ZERO, false, "No zero depreciation add-on.");

        assertEquals(15, result.metalPercent());
        assertMoney("3200", result.lines().get(0).admissible());
        assertMoney("10030", result.lines().get(1).admissible());
        assertMoney("7250", result.lines().get(2).admissible());
        assertMoney("4500", result.lines().get(3).admissible());
        assertMoney("24980", result.admissible());
        assertMoney("1000", result.compulsoryExcess());
        assertMoney("23980", result.payable());
        assertFalse(result.stopped());
    }

    @Test
    void case2TwoWheelerWithPaintingRoundsHalfRupeeUpAtTheEnd() {
        Result result = AssessmentCalculator.calculate(
                List.of(
                        part("Fuel tank", Material.METAL, "5250"),
                        part("Headlamp", Material.PLASTIC, "1899"),
                        painting("Painting", "3000"),
                        labour("Labour", "1200")),
                VehicleClass.TWO_WHEELER, null, 2021, LocalDate.of(2026, 3, 10),
                rs("60000"), BigDecimal.ZERO, false, "No zero depreciation add-on.");

        assertEquals(40, result.metalPercent());
        // Painting is split into a material line and a labour line, so 4 inputs give 5 lines
        assertEquals(5, result.lines().size());
        assertMoney("3150", result.lines().get(0).admissible());
        // The line keeps its paise: no line is rounded to a rupee
        assertMoney("949.50", result.lines().get(1).admissible());
        assertMoney("375", result.lines().get(2).admissible());
        assertMoney("2250", result.lines().get(3).admissible());
        assertMoney("1200", result.lines().get(4).admissible());
        assertMoney("7924.50", result.admissible());
        assertMoney("100", result.compulsoryExcess());
        // Net is 7824.50, and exactly half a rupee rounds up
        assertMoney("7825", result.payable());
        assertFalse(result.stopped());
    }

    @Test
    void case3ZeroDepreciationClaimAboveSeventyFivePercentOfIdvIsStopped() {
        Result result = AssessmentCalculator.calculate(
                List.of(
                        part("Door", Material.METAL, "50000"),
                        part("Rear bumper", Material.PLASTIC, "20000"),
                        labour("Labour", "10000")),
                VehicleClass.CAR, 1600, 2024, LocalDate.of(2026, 5, 4),
                rs("100000"), BigDecimal.ZERO, true, "Zero depreciation add-on applies.");

        assertMoney("80000", result.admissible());
        assertMoney("2000", result.compulsoryExcess());
        assertMoney("78000", result.payable());
        // The repair (80,000) is more than 75 percent of the IDV (75,000)
        assertTrue(result.repairOver75());
        assertFalse(result.payableOverIdv());
        assertTrue(result.stopped());
    }
}