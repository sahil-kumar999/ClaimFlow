package com.claimflow.claims_core.domain;

public enum RejectionReason {
	DAMAGE_NOT_COVERED,
	LATE_INTIMATION,
	FRAUD_SUSPECTED,
	INSURED_WITHDREW,
	PRE_EXISTING_DAMAGE,
	TOTAL_LOSS,
	OTHER;

	public String label() {
		return switch (this) {
			case DAMAGE_NOT_COVERED -> "Damage is not covered";
			case LATE_INTIMATION -> "Late intimation";
			case FRAUD_SUSPECTED -> "Fraud suspected";
			case INSURED_WITHDREW -> "Insured withdrew the claim";
			case PRE_EXISTING_DAMAGE -> "Pre-existing damage";
			case TOTAL_LOSS -> "Repair is a total loss and is out of scope";
			case OTHER -> "Other";
		};
	}
}
