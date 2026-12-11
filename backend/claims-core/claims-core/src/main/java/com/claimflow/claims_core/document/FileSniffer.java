package com.claimflow.claims_core.document;

/**
 * Decides what a file is from its bytes, not from its name.
 */
public final class FileSniffer {

	private FileSniffer() {
	}

	public static String detect(byte[] data) {
		if (data == null || data.length < 4) {
			return null;
		}
		if (data[0] == '%' && data[1] == 'P' && data[2] == 'D' && data[3] == 'F') {
			return "application/pdf";
		}
		if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
			return "image/jpeg";
		}
		if (data.length >= 8
				&& (data[0] & 0xFF) == 0x89
				&& data[1] == 0x50
				&& data[2] == 0x4E
				&& data[3] == 0x47) {
			return "image/png";
		}
		if (data.length >= 12
				&& data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
				&& data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
			return "image/webp";
		}
		return null;
	}

	public static boolean isImage(String detected) {
		return detected != null && detected.startsWith("image/");
	}
}
