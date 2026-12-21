package com.claimflow.claims_core.domain;

public enum Role {
	ADMIN,
	HEAD_OF_MOTOR_CLAIMS,
	CLAIMS_MANAGER,
	CLAIMS_OFFICER,
	SURVEYOR,
	FINANCE,
	VIEWER;

	public String designation() {
		return switch (this) {
			case ADMIN -> "Administrator";
			case HEAD_OF_MOTOR_CLAIMS -> "Head of Motor Claims";
			case CLAIMS_MANAGER -> "Claims Manager";
			case CLAIMS_OFFICER -> "Claims Officer";
			case SURVEYOR -> "Surveyor";
			case FINANCE -> "Finance";
			case VIEWER -> "Viewer";
		};
	}
}
