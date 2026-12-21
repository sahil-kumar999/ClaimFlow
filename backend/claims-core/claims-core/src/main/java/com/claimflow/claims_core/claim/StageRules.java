package com.claimflow.claims_core.claim;

import com.claimflow.claims_core.domain.Stage;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The only legal stage moves. Anything else is refused by the API.
 * Closed returns to settled, which is the reopen, not a skip.
 */
public final class StageRules {

	private static final Map<Stage, Set<Stage>> NEXT = Map.of(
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

	private StageRules() {
	}

	public static boolean allowed(Stage from, Stage to) {
		return NEXT.getOrDefault(from, Set.of()).contains(to);
	}

	public static Set<Stage> next(Stage from) {
		return NEXT.getOrDefault(from, EnumSet.noneOf(Stage.class));
	}
}
