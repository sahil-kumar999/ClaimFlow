package com.claimflow.claims_core.document;

import com.claimflow.claims_core.domain.DocType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class RequiredDocuments {

	public static final List<DocType> OWN_DAMAGE = List.of(
			DocType.DRIVING_LICENCE,
			DocType.REGISTRATION_CERTIFICATE,
			DocType.DAMAGE_PHOTO,
			DocType.GARAGE_BILL);

	private RequiredDocuments() {
	}

	public static List<DocType> missing(Set<DocType> present) {
		List<DocType> missing = new ArrayList<>();
		for (DocType type : OWN_DAMAGE) {
			if (!present.contains(type)) {
				missing.add(type);
			}
		}
		return missing;
	}
}
