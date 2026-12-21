package com.claimflow.claims_core.common;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

	private final HttpStatus status;
	private final String code;

	public ApiException(HttpStatus status, String code, String message) {
		super(message);
		this.status = status;
		this.code = code;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCode() {
		return code;
	}

	public static ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found.");
	}

	public static ApiException validation(String message) {
		return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION", message);
	}

	public static ApiException of(HttpStatus status, String code, String message) {
		return new ApiException(status, code, message);
	}
}
