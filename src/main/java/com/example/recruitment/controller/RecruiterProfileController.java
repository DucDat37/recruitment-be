package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.recruiter.RecruiterProfileResponse;
import com.example.recruitment.dto.recruiter.UpdateRecruiterProfileRequest;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.RecruiterProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The recruiter's own profile (UC-11). Access is restricted to RECRUITER by SecurityConfig. */
@RestController
@RequestMapping("/api/recruiter/profile")
@RequiredArgsConstructor
public class RecruiterProfileController {

	private final RecruiterProfileService recruiterProfileService;

	@GetMapping
	public ApiResponse<RecruiterProfileResponse> getMine(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(recruiterProfileService.getMine(principal.id()),
				"Lấy hồ sơ nhà tuyển dụng thành công.");
	}

	@PutMapping
	public ApiResponse<RecruiterProfileResponse> updateMine(@AuthenticationPrincipal AuthUser principal,
															@Valid @RequestBody UpdateRecruiterProfileRequest request) {
		return ApiResponse.success(recruiterProfileService.updateMine(principal.id(), request),
				"Cập nhật hồ sơ nhà tuyển dụng thành công.");
	}
}
