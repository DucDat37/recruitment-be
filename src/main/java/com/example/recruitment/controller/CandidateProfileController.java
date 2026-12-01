package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.candidate.CandidateProfileResponse;
import com.example.recruitment.dto.candidate.UpdateCandidateProfileRequest;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.CandidateProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The candidate's own personal profile (UC-12). Access is restricted to CANDIDATE by SecurityConfig. */
@RestController
@RequestMapping("/api/candidate/profile")
@RequiredArgsConstructor
public class CandidateProfileController {

	private final CandidateProfileService candidateProfileService;

	@GetMapping
	public ApiResponse<CandidateProfileResponse> getMine(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(candidateProfileService.getMine(principal.id()),
				"Lấy hồ sơ ứng viên thành công.");
	}

	@PutMapping
	public ApiResponse<CandidateProfileResponse> upsertMine(@AuthenticationPrincipal AuthUser principal,
															@Valid @RequestBody UpdateCandidateProfileRequest request) {
		return ApiResponse.success(candidateProfileService.upsertMine(principal.id(), request),
				"Lưu hồ sơ ứng viên thành công.");
	}
}
