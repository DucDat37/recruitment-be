package com.example.recruitment.service;

import com.example.recruitment.dto.candidate.CandidateProfileResponse;
import com.example.recruitment.dto.candidate.UpdateCandidateProfileRequest;
import com.example.recruitment.entity.CandidateProfile;
import com.example.recruitment.entity.User;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CandidateProfileRepository;
import com.example.recruitment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A candidate's own personal profile (UC-12). Registration does not create the profile; the first update
 * creates it.
 */
@Service
@RequiredArgsConstructor
public class CandidateProfileService {

	private final CandidateProfileRepository candidateProfileRepository;
	private final UserRepository userRepository;

	@Transactional(readOnly = true)
	public CandidateProfileResponse getMine(Long userId) {
		CandidateProfile profile = candidateProfileRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CANDIDATE_PROFILE_NOT_FOUND",
						"Bạn chưa tạo hồ sơ ứng viên."));
		return toResponse(profile);
	}

	/**
	 * Creates the profile on the first call and replaces every editable field afterwards. A null discoverable
	 * keeps the stored value. Flushes before building the response so that the timestamps reflect the saved row.
	 */
	@Transactional
	public CandidateProfileResponse upsertMine(Long userId, UpdateCandidateProfileRequest request) {
		String fullName = request.fullName().trim();
		CandidateProfile profile = candidateProfileRepository.findById(userId)
				.orElseGet(() -> new CandidateProfile(userId, fullName));
		profile.setFullName(fullName);
		profile.setHeadline(trimToNull(request.headline()));
		profile.setPhone(trimToNull(request.phone()));
		profile.setAddress(trimToNull(request.address()));
		if (request.discoverable() != null) {
			profile.setDiscoverable(request.discoverable());
		}
		return toResponse(candidateProfileRepository.saveAndFlush(profile));
	}

	private CandidateProfileResponse toResponse(CandidateProfile profile) {
		User user = userRepository.findById(profile.getUserId())
				.orElseThrow(() -> new IllegalStateException("Candidate profile " + profile.getUserId() + " has no user"));
		return new CandidateProfileResponse(profile.getUserId(), user.getEmail(), profile.getFullName(),
				profile.getHeadline(), profile.getPhone(), profile.getAddress(), profile.getAvatarUrl(), profile.isDiscoverable(),
				profile.getCreatedAt(), profile.getUpdatedAt());
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
