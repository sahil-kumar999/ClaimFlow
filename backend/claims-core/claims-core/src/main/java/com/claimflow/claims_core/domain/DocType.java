package com.claimflow.claims_core.domain;

public enum DocType {
	DRIVING_LICENCE,
	REGISTRATION_CERTIFICATE,
	DAMAGE_PHOTO,
	GARAGE_BILL;

	public String label() {
		return switch (this) {
			case DRIVING_LICENCE -> "driving licence";
			case REGISTRATION_CERTIFICATE -> "registration certificate";
			case DAMAGE_PHOTO -> "damage photograph";
			case GARAGE_BILL -> "garage bill";
		};
	}
}
