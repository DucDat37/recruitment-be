package com.example.recruitment.service;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class ResumeFileTypeTest {

	static byte[] zip(String... entryNames) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			for (String name : entryNames) {
				zip.putNextEntry(new ZipEntry(name));
				zip.write("<xml/>".getBytes(StandardCharsets.UTF_8));
				zip.closeEntry();
			}
			zip.setComment("created by a test");
		}
		return bytes.toByteArray();
	}

	static byte[] docx() throws IOException {
		return zip("[Content_Types].xml", "_rels/.rels", "word/document.xml");
	}

	@Test
	void detectsPdfBySignature() {
		byte[] content = "%PDF-1.7\n%âãÏÓ\n1 0 obj".getBytes(StandardCharsets.ISO_8859_1);

		assertThat(ResumeFileType.detect(content)).contains(ResumeFileType.PDF);
	}

	@Test
	void detectsDocxByMainDocumentEntry() throws IOException {
		assertThat(ResumeFileType.detect(docx())).contains(ResumeFileType.DOCX);
	}

	@Test
	void rejectsZipWithoutWordDocument() throws IOException {
		assertThat(ResumeFileType.detect(zip("[Content_Types].xml", "xl/workbook.xml"))).isEmpty();
	}

	@Test
	void rejectsTruncatedZip() throws IOException {
		byte[] full = docx();
		byte[] truncated = java.util.Arrays.copyOf(full, full.length / 2);

		assertThat(ResumeFileType.detect(truncated)).isEmpty();
	}

	@Test
	void rejectsOtherContent() {
		assertThat(ResumeFileType.detect("hello".getBytes(StandardCharsets.UTF_8))).isEmpty();
		assertThat(ResumeFileType.detect(new byte[0])).isEmpty();
		assertThat(ResumeFileType.detect(null)).isEmpty();
	}

	@Test
	void reportsContentTypeAndExtension() {
		assertThat(ResumeFileType.PDF.contentType()).isEqualTo("application/pdf");
		assertThat(ResumeFileType.DOCX.extension()).isEqualTo("docx");
	}
}
