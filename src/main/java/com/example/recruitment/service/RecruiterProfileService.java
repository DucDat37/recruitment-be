package com.example.recruitment.service;

import com.example.recruitment.dto.recruiter.CompanySummaryResponse;
import com.example.recruitment.dto.recruiter.RecruiterProfileResponse;
import com.example.recruitment.dto.recruiter.UpdateRecruiterProfileRequest;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.User;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import com.example.recruitment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A recruiter's own profile (UC-11). Every member of a company may view and edit their own profile, whatever
 * their role and whatever the review status of the company.
 */
@Service
@RequiredArgsConstructor
public class RecruiterProfileService {

	private final RecruiterProfileRepository recruiterProfileRepository;
	private final UserRepository userRepository;
	private final CompanyRepository companyRepository;

	@Transactional(readOnly = true)
	public RecruiterProfileResponse getMine(Long userId) {
		return toResponse(findProfile(userId));
	}

	/** Replaces the editable fields. The company and the role are never changed here. */
	@Transactional
	public RecruiterProfileResponse updateMine(Long userId, UpdateRecruiterProfileRequest request) {
		RecruiterProfile profile = findProfile(userId);
		profile.setFullName(request.fullName().trim());
		profile.setJobTitle(trimToNull(request.jobTitle()));
		profile.setPhone(trimToNull(request.phone()));
		return toResponse(profile);
	}

	private RecruiterProfileResponse toResponse(RecruiterProfile profile) {
		User user = userRepository.findById(profile.getUserId())
				.orElseThrow(() -> new IllegalStateException("Recruiter profile " + profile.getUserId() + " has no user"));
		Company company = companyRepository.findById(profile.getCompanyId())
				.orElseThrow(() -> new IllegalStateException("Recruiter profile " + profile.getUserId() + " has no company"));
		return new RecruiterProfileResponse(profile.getUserId(), user.getEmail(), profile.getFullName(),
				profile.getJobTitle(), profile.getPhone(), profile.getMembershipRole(), profile.getJoinedAt(),
				CompanySummaryResponse.from(company));
	}

	private RecruiterProfile findProfile(Long userId) {
		return recruiterProfileRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RECRUITER_PROFILE_NOT_FOUND",
						"Bạn chưa thuộc công ty nào. Hãy đăng ký công ty hoặc gửi yêu cầu gia nhập."));
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
