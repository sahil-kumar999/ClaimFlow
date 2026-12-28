package com.claimflow.claims_core.claim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.claimflow.claims_core.domain.Stage;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StageRulesAllMovesTest {

    // The agreed sequence from the BRD, written out separately from StageRules
    private static final Map<Stage, Set<Stage>> EXPECTED = Map.of(
            Stage.REGISTERED, Set.of(Stage.SURVEY_ASSIGNED, Stage.CANCELLED),
            Stage.SURVEY_ASSIGNED, Set.of(Stage.INSPECTED, Stage.CANCELLED),
            Stage.INSPECTED, Set.of(Stage.ASSESSED, Stage.CANCELLED),
            Stage.ASSESSED, Set.of(Stage.APPROVED, Stage.REJECTED, Stage.CANCELLED),
            Stage.APPROVED, Set.of(Stage.REPAIRED),
            Stage.REJECTED, Set.of(Stage.CLOSED),
            Stage.REPAIRED, Set.of(Stage.SETTLED),
            Stage.SETTLED, Set.of(Stage.CLOSED),
            Stage.CLOSED, Set.of(Stage.SETTLED),
            Stage.CANCELLED, Set.of());

    @Test
    void everyStagePairMatchesTheAgreedSequence() {
        for (Stage from : Stage.values()) {
            for (Stage to : Stage.values()) {
                boolean expected = EXPECTED.getOrDefault(from, Set.of()).contains(to);
                assertEquals(expected, StageRules.allowed(from, to),
                        "Unexpected result for " + from + " -> " + to);
            }
        }
    }

    @Test
    void forwardMovesNeverSkipAStageOnTheMainPath() {
        List<Stage> path = List.of(
                Stage.REGISTERED, Stage.SURVEY_ASSIGNED, Stage.INSPECTED, Stage.ASSESSED,
                Stage.APPROVED, Stage.REPAIRED, Stage.SETTLED, Stage.CLOSED);

        for (int i = 0; i < path.size(); i++) {
            for (int j = i + 2; j < path.size(); j++) {
                assertFalse(StageRules.allowed(path.get(i), path.get(j)),
                        "Stage skipped: " + path.get(i) + " -> " + path.get(j));
            }
        }
    }
}
