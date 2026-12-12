package com.example.recruitment.service;

import com.example.recruitment.common.ImageUploadValidator;
import com.example.recruitment.dto.candidate.CandidateProfileResponse;
import com.example.recruitment.entity.CandidateProfile;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CandidateProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Avatar of a candidate (UC-12). The candidate must already have a profile; upload does not create one.
 *
 * <p>The new image is uploaded first, then saved. The old image is deleted only after the save succeeds, and the
 * new one is deleted if the save fails.</p>
 */
@Service
@RequiredArgsConstructor
public class CandidateAvatarService {

	private final CandidateProfileRepository candidateProfileRepository;
	private final CandidateProfileService candidateProfileService;
	private final CloudinaryStorageService storageService;

	/**
	 * Replaces the candidate's avatar with the uploaded image.
	 *
	 * @throws ApiException 400 INVALID_IMAGE_FILE or FILE_TOO_LARGE for an unusable file; 404
	 *                      CANDIDATE_PROFILE_NOT_FOUND when the candidate has no profile yet
	 */
	public CandidateProfileResponse updateAvatar(Long userId, MultipartFile file) {
		byte[] content = ImageUploadValidator.read(file);
		CandidateProfile profile = candidateProfileRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CANDIDATE_PROFILE_NOT_FOUND",
						"Bạn chưa tạo hồ sơ ứng viên."));

		String oldKey = profile.getAvatarKey();
		CloudinaryStorageService.StoredImage stored = storageService.uploadImage(content,
				"candidates/" + userId + "/avatar-" + UUID.randomUUID());
		profile.setAvatarKey(stored.publicId());
		profile.setAvatarUrl(stored.url());
		try {
			candidateProfileRepository.save(profile);
		} catch (RuntimeException ex) {
			storageService.deleteImageQuietly(stored.publicId());
			throw ex;
		}
		storageService.deleteImageQuietly(oldKey);
		return candidateProfileService.getMine(userId);
	}
}
