package com.claimflow.claims_core.claim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.claimflow.claims_core.domain.Stage;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StageRulesTest {

    @Test
    void registeredClaimCanMoveToSurveyAssigned() {
        assertTrue(StageRules.allowed(Stage.REGISTERED, Stage.SURVEY_ASSIGNED));
    }

    @Test
    void registeredClaimCannotSkipToInspected() {
        assertFalse(StageRules.allowed(Stage.REGISTERED, Stage.INSPECTED));
    }

    @Test
    void registeredClaimCannotSkipToApproved() {
        assertFalse(StageRules.allowed(Stage.REGISTERED, Stage.APPROVED));
    }

    @Test
    void approvedClaimCanOnlyMoveToRepaired() {
        assertEquals(Set.of(Stage.REPAIRED), StageRules.next(Stage.APPROVED));
    }

    @Test
    void cancelledClaimHasNoNextStage() {
        assertEquals(Set.of(), StageRules.next(Stage.CANCELLED));
    }
}
