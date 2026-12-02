package com.example.recruitment.service;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Resume file formats accepted by UC-15, recognised from the file content rather than from the file name or
 * the Content-Type header sent by the client.
 */
public enum ResumeFileType {

	PDF("application/pdf", "pdf"),
	DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx");

	private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);
	private static final int ZIP_LOCAL_HEADER = 0x04034b50;
	private static final int ZIP_CENTRAL_HEADER = 0x02014b50;
	private static final int ZIP_END_OF_CENTRAL_DIRECTORY = 0x06054b50;
	private static final int END_OF_CENTRAL_DIRECTORY_SIZE = 22;
	private static final int MAX_ZIP_COMMENT = 0xFFFF;
	private static final String DOCX_MAIN_PART = "word/document.xml";

	private final String contentType;
	private final String extension;

	ResumeFileType(String contentType, String extension) {
		this.contentType = contentType;
		this.extension = extension;
	}

	public String contentType() {
		return contentType;
	}

	public String extension() {
		return extension;
	}

	/** The format of {@code content}, or empty when it is neither a PDF nor a Word (.docx) document. */
	public static Optional<ResumeFileType> detect(byte[] content) {
		if (content == null) {
			return Optional.empty();
		}
		if (startsWith(content, PDF_SIGNATURE)) {
			return Optional.of(PDF);
		}
		if (isDocx(content)) {
			return Optional.of(DOCX);
		}
		return Optional.empty();
	}

	private static boolean startsWith(byte[] content, byte[] prefix) {
		if (content.length < prefix.length) {
			return false;
		}
		for (int i = 0; i < prefix.length; i++) {
			if (content[i] != prefix[i]) {
				return false;
			}
		}
		return true;
	}

	/**
	 * A .docx file is a ZIP archive that contains {@code word/document.xml}. The entry names are read from the
	 * ZIP central directory, so nothing is decompressed.
	 */
	private static boolean isDocx(byte[] content) {
		if (content.length < END_OF_CENTRAL_DIRECTORY_SIZE || readInt(content, 0) != ZIP_LOCAL_HEADER) {
			return false;
		}
		int end = findEndOfCentralDirectory(content);
		if (end < 0) {
			return false;
		}
		int entries = readShort(content, end + 10);
		long offset = readInt(content, end + 16) & 0xFFFFFFFFL;
		int position = (int) Math.min(offset, Integer.MAX_VALUE);
		for (int i = 0; i < entries; i++) {
			if (position < 0 || position + 46 > content.length || readInt(content, position) != ZIP_CENTRAL_HEADER) {
				return false;
			}
			int nameLength = readShort(content, position + 28);
			int extraLength = readShort(content, position + 30);
			int commentLength = readShort(content, position + 32);
			int nameStart = position + 46;
			if (nameStart + nameLength > content.length) {
				return false;
			}
			String name = new String(content, nameStart, nameLength, StandardCharsets.UTF_8);
			if (DOCX_MAIN_PART.equals(name)) {
				return true;
			}
			position = nameStart + nameLength + extraLength + commentLength;
		}
		return false;
	}

	private static int findEndOfCentralDirectory(byte[] content) {
		int last = content.length - END_OF_CENTRAL_DIRECTORY_SIZE;
		int first = Math.max(0, last - MAX_ZIP_COMMENT);
		for (int i = last; i >= first; i--) {
			if (readInt(content, i) == ZIP_END_OF_CENTRAL_DIRECTORY) {
				return i;
			}
		}
		return -1;
	}

	private static int readShort(byte[] content, int index) {
		return (content[index] & 0xFF) | (content[index + 1] & 0xFF) << 8;
	}

	private static int readInt(byte[] content, int index) {
		return readShort(content, index) | readShort(content, index + 2) << 16;
	}
}
