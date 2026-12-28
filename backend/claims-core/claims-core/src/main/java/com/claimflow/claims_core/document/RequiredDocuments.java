package com.claimflow.claims_core.document;

import com.claimflow.claims_core.claim.Claim;
import com.claimflow.claims_core.domain.DocType;
import com.claimflow.claims_core.domain.SettlementMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class RequiredDocuments {

	/** All four documents, required for reimbursement (own-damage) claims. */
	public static final List<DocType> OWN_DAMAGE = List.of(
			DocType.DRIVING_LICENCE,
			DocType.REGISTRATION_CERTIFICATE,
			DocType.DAMAGE_PHOTO,
			DocType.GARAGE_BILL);

	/** For cashless claims the garage bills the insurer directly, so the bill is optional. */
	public static final List<DocType> CASHLESS = List.of(
			DocType.DRIVING_LICENCE,
			DocType.REGISTRATION_CERTIFICATE,
			DocType.DAMAGE_PHOTO);

	private RequiredDocuments() {
	}

	/** Required documents for the claim's settlement type (claim subtype). */
	public static List<DocType> forClaim(Claim claim) {
		if (claim != null && claim.getSettlementMode() == SettlementMode.CASHLESS) {
			return CASHLESS;
		}
		return OWN_DAMAGE;
	}

	public static String claimType(Claim claim) {
		return claim == null || claim.getSettlementMode() == null
				? "OWN_DAMAGE" : claim.getSettlementMode().name();
	}

	public static List<DocType> missing(Set<DocType> present) {
		return missing(OWN_DAMAGE, present);
	}

	public static List<DocType> missing(List<DocType> required, Set<DocType> present) {
		List<DocType> missing = new ArrayList<>();
		for (DocType type : required) {
			if (!present.contains(type)) {
				missing.add(type);
			}
		}
		return missing;
	}
}
