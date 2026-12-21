package com.claimflow.claims_core.domain;

public enum CoverType {
	COMPREHENSIVE,
	THIRD_PARTY,
	SAOD;

	public boolean allowsOwnDamage() {
		return this != THIRD_PARTY;
	}
}
