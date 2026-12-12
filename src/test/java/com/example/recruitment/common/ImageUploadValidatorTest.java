package com.example.recruitment.common;

import com.example.recruitment.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageUploadValidatorTest {

	private static final byte[] PNG_BYTES = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
	private static final byte[] JPEG_BYTES = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0};
	private static final byte[] WEBP_BYTES = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};

	private static MockMultipartFile file(String name, String contentType, byte[] content) {
		return new MockMultipartFile("file", name, contentType, content);
	}

	@Test
	void acceptsPngJpegAndWebpByTheirContent() {
		assertThat(ImageUploadValidator.read(file("logo.png", "image/png", PNG_BYTES))).isEqualTo(PNG_BYTES);
		assertThat(ImageUploadValidator.read(file("photo.jpg", "image/jpeg", JPEG_BYTES))).isEqualTo(JPEG_BYTES);
		assertThat(ImageUploadValidator.read(file("logo.webp", "image/webp", WEBP_BYTES))).isEqualTo(WEBP_BYTES);
	}

	@Test
	void rejectsContentThatIsNotAnAcceptedImageEvenWithImageNameAndType() {
		byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".getBytes(StandardCharsets.UTF_8);

		assertThatThrownBy(() -> ImageUploadValidator.read(file("logo.png", "image/png", svg)))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("INVALID_IMAGE_FILE"));
	}

	@Test
	void rejectsMissingAndEmptyFiles() {
		assertThatThrownBy(() -> ImageUploadValidator.read(null))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("INVALID_IMAGE_FILE"));
		assertThatThrownBy(() -> ImageUploadValidator.read(file("logo.png", "image/png", new byte[0])))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("INVALID_IMAGE_FILE"));
	}

	@Test
	void rejectsImagesLargerThanTheLimit() {
		byte[] tooBig = new byte[(int) ImageUploadValidator.MAX_BYTES + 1];
		System.arraycopy(PNG_BYTES, 0, tooBig, 0, PNG_BYTES.length);

		assertThatThrownBy(() -> ImageUploadValidator.read(file("logo.png", "image/png", tooBig)))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("FILE_TOO_LARGE"));
	}
}
