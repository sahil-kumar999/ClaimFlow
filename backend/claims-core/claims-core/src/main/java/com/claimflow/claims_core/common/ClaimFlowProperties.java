package com.claimflow.claims_core.common;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "claimflow")
public class ClaimFlowProperties {

	private boolean seed;
	private final Jwt jwt = new Jwt();
	private final Storage storage = new Storage();

	public boolean isSeed() {
		return seed;
	}

	public void setSeed(boolean seed) {
		this.seed = seed;
	}

	public Jwt getJwt() {
		return jwt;
	}

	public Storage getStorage() {
		return storage;
	}

	public static class Jwt {
		private String secret;
		private long ttlMinutes = 720;

		public String getSecret() {
			return secret;
		}

		public void setSecret(String secret) {
			this.secret = secret;
		}

		public long getTtlMinutes() {
			return ttlMinutes;
		}

		public void setTtlMinutes(long ttlMinutes) {
			this.ttlMinutes = ttlMinutes;
		}
	}

	public static class Storage {
		private String documents = "./data/documents";
		private String imports = "./data/imports";

		public String getDocuments() {
			return documents;
		}

		public void setDocuments(String documents) {
			this.documents = documents;
		}

		public String getImports() {
			return imports;
		}

		public void setImports(String imports) {
			this.imports = imports;
		}
	}
}
