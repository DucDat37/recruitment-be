package com.example.recruitment.common;

import com.example.recruitment.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Checks an uploaded image (company logo or candidate avatar): PNG, JPG or WebP, at most 2 MB. The type is read
 * from the first bytes of the file, not from its name or the content type the client sent.
 */
public final class ImageUploadValidator {

	/** Largest accepted image, in bytes. */
	public static final long MAX_BYTES = 2L * 1024 * 1024;

	private ImageUploadValidator() {
	}

	/**
	 * Returns the file content once it has been checked.
	 *
	 * @throws ApiException 400 INVALID_IMAGE_FILE when no file is sent, it cannot be read, or it is not a PNG, JPG
	 *                      or WebP image; 400 FILE_TOO_LARGE when it is larger than {@link #MAX_BYTES}
	 */
	public static byte[] read(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw invalid("Vui lòng chọn ảnh để tải lên.");
		}
		if (file.getSize() > MAX_BYTES) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE", "Ảnh không được vượt quá 2 MB.");
		}
		byte[] content;
		try {
			content = file.getBytes();
		} catch (IOException ex) {
			throw invalid("Không đọc được file ảnh.");
		}
		if (!isPng(content) && !isJpeg(content) && !isWebp(content)) {
			throw invalid("Chỉ chấp nhận ảnh PNG, JPG hoặc WebP.");
		}
		return content;
	}

	static boolean isPng(byte[] c) {
		return c.length >= 4 && (c[0] & 0xFF) == 0x89 && c[1] == 'P' && c[2] == 'N' && c[3] == 'G';
	}

	static boolean isJpeg(byte[] c) {
		return c.length >= 3 && (c[0] & 0xFF) == 0xFF && (c[1] & 0xFF) == 0xD8 && (c[2] & 0xFF) == 0xFF;
	}

	static boolean isWebp(byte[] c) {
		return c.length >= 12 && c[0] == 'R' && c[1] == 'I' && c[2] == 'F' && c[3] == 'F'
				&& c[8] == 'W' && c[9] == 'E' && c[10] == 'B' && c[11] == 'P';
	}

	private static ApiException invalid(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE_FILE", message);
	}
}
