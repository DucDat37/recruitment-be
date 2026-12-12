package com.example.recruitment.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.example.recruitment.config.AppProperties;
import com.example.recruitment.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

/**
 * Stores private files in Cloudinary. Files are uploaded as {@code raw} assets with the {@code authenticated}
 * delivery type, so they have no public URL; they are read through short-lived signed links.
 *
 * <p>When {@code app.cloudinary.url} is blank the application still starts, and every call answers
 * 503 STORAGE_NOT_CONFIGURED.</p>
 */
@Slf4j
@Service
public class CloudinaryStorageService {

	private static final String RESOURCE_TYPE = "raw";
	private static final String DELIVERY_TYPE = "authenticated";
	/** Public images (company logos, candidate avatars) are plain image assets with a public URL. */
	private static final String IMAGE_RESOURCE_TYPE = "image";
	private static final String PUBLIC_DELIVERY_TYPE = "upload";

	private final Cloudinary cloudinary;

	public CloudinaryStorageService(AppProperties properties) {
		String url = properties.cloudinary() == null ? null : properties.cloudinary().url();
		this.cloudinary = url == null || url.isBlank() ? null : new Cloudinary(url.trim());
		if (this.cloudinary == null) {
			log.warn("CLOUDINARY_URL is not set: resume uploads are disabled");
		}
	}

	/**
	 * Uploads {@code content} under {@code publicId}. Fails instead of overwriting an existing file.
	 *
	 * @throws ApiException 502 FILE_UPLOAD_FAILED when Cloudinary rejects the upload or cannot be reached
	 */
	public void upload(byte[] content, String publicId) {
		Cloudinary client = client();
		try {
			client.uploader().upload(content, ObjectUtils.asMap(
					"public_id", publicId,
					"resource_type", RESOURCE_TYPE,
					"type", DELIVERY_TYPE,
					"overwrite", false,
					"unique_filename", false,
					"use_filename", false));
		} catch (Exception ex) {
			log.error("Cloudinary upload of {} failed", publicId, ex);
			throw new ApiException(HttpStatus.BAD_GATEWAY, "FILE_UPLOAD_FAILED",
					"Không tải được file lên kho lưu trữ. Vui lòng thử lại sau.");
		}
	}

	/** Deletes a file, logging instead of failing; used to clean up after a failed save. */
	/*
	 * Only called for a file that no row references yet (an upload whose database write failed). Never call it
	 * for a resume file: applications keep pointing at it through resume_snapshot_key (contract section 9B).
	 */
	public void deleteQuietly(String publicId) {
		if (cloudinary == null) {
			return;
		}
		try {
			cloudinary.uploader().destroy(publicId, ObjectUtils.asMap(
					"resource_type", RESOURCE_TYPE,
					"type", DELIVERY_TYPE,
					"invalidate", true));
		} catch (Exception ex) {
			log.error("Cloudinary delete of {} failed; the file is left orphaned", publicId, ex);
		}
	}

	/** A signed link to the file that stops working at {@code expiresAt}. */
	public String createDownloadUrl(String publicId, Instant expiresAt) {
		Cloudinary client = client();
		Map<String, Object> options = ObjectUtils.asMap(
				"resource_type", RESOURCE_TYPE,
				"type", DELIVERY_TYPE,
				"expires_at", expiresAt.getEpochSecond());
		try {
			return client.privateDownload(publicId, null, options);
		} catch (Exception ex) {
			log.error("Could not sign a Cloudinary download link for {}", publicId, ex);
			throw new ApiException(HttpStatus.BAD_GATEWAY, "FILE_LINK_FAILED",
					"Không tạo được đường dẫn xem file. Vui lòng thử lại sau.");
		}
	}

	/** A public image in Cloudinary: its public id, to delete it later, and its public URL. */
	public record StoredImage(String publicId, String url) {
	}

	/**
	 * Uploads a public image under {@code publicId}. Fails instead of overwriting an existing file.
	 *
	 * @throws ApiException 502 FILE_UPLOAD_FAILED when Cloudinary rejects the upload or cannot be reached
	 */
	public StoredImage uploadImage(byte[] content, String publicId) {
		Cloudinary client = client();
		try {
			Map<?, ?> result = client.uploader().upload(content, ObjectUtils.asMap(
					"public_id", publicId,
					"resource_type", IMAGE_RESOURCE_TYPE,
					"type", PUBLIC_DELIVERY_TYPE,
					"overwrite", false,
					"unique_filename", false,
					"use_filename", false));
			return new StoredImage(String.valueOf(result.get("public_id")),
					String.valueOf(result.get("secure_url")));
		} catch (Exception ex) {
			log.error("Cloudinary upload of image {} failed", publicId, ex);
			throw new ApiException(HttpStatus.BAD_GATEWAY, "FILE_UPLOAD_FAILED",
					"Không tải được ảnh lên kho lưu trữ. Vui lòng thử lại sau.");
		}
	}

	/** Deletes a public image, logging instead of failing. A null or blank id does nothing. */
	public void deleteImageQuietly(String publicId) {
		if (cloudinary == null || publicId == null || publicId.isBlank()) {
			return;
		}
		try {
			cloudinary.uploader().destroy(publicId, ObjectUtils.asMap(
					"resource_type", IMAGE_RESOURCE_TYPE,
					"type", PUBLIC_DELIVERY_TYPE,
					"invalidate", true));
		} catch (Exception ex) {
			log.error("Cloudinary delete of image {} failed; the file is left orphaned", publicId, ex);
		}
	}

	private Cloudinary client() {
		if (cloudinary == null) {
			throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_NOT_CONFIGURED",
					"Hệ thống lưu trữ file chưa được cấu hình. Vui lòng liên hệ quản trị viên.");
		}
		return cloudinary;
	}
}
