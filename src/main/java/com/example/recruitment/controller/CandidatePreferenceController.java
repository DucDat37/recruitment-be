package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.candidate.CandidatePreferenceResponse;
import com.example.recruitment.dto.candidate.UpdateCandidatePreferenceRequest;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.CandidatePreferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The candidate's own job preferences (UC-13). Access is restricted to CANDIDATE by SecurityConfig. */
@RestController
@RequestMapping("/api/candidate/preferences")
@RequiredArgsConstructor
public class CandidatePreferenceController {

	private final CandidatePreferenceService candidatePreferenceService;

	@GetMapping
	public ApiResponse<CandidatePreferenceResponse> getMine(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(candidatePreferenceService.getMine(principal.id()),
				"Lấy nguyện vọng việc làm thành công.");
	}

	@PutMapping
	public ApiResponse<CandidatePreferenceResponse> upsertMine(@AuthenticationPrincipal AuthUser principal,
															   @Valid @RequestBody UpdateCandidatePreferenceRequest request) {
		return ApiResponse.success(candidatePreferenceService.upsertMine(principal.id(), request),
				"Lưu nguyện vọng việc làm thành công.");
	}
}
