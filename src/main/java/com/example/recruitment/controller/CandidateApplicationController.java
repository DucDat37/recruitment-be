package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.application.ApplicationHistoryResponse;
import com.example.recruitment.dto.application.CandidateApplicationResponse;
import com.example.recruitment.dto.application.SubmitApplicationRequest;
import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.CandidateApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The candidate's own applications (UC-34, UC-35, UC-38). Access is restricted to CANDIDATE by SecurityConfig. */
@RestController
@RequestMapping("/api/candidate/applications")
@RequiredArgsConstructor
public class CandidateApplicationController {

	private final CandidateApplicationService candidateApplicationService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<CandidateApplicationResponse> submit(@AuthenticationPrincipal AuthUser principal,
															@Valid @RequestBody SubmitApplicationRequest request) {
		return ApiResponse.success(candidateApplicationService.submit(principal.id(), request),
				"Nộp đơn ứng tuyển thành công.");
	}

	@GetMapping
	public ApiResponse<PageResponse<CandidateApplicationResponse>> list(@AuthenticationPrincipal AuthUser principal,
																		@RequestParam(required = false) ApplicationStatus status,
																		@RequestParam(defaultValue = "0") int page,
																		@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(candidateApplicationService.list(principal.id(), status, page, size),
				"Lấy danh sách đơn ứng tuyển thành công.");
	}

	@PatchMapping("/{id}/withdraw")
	public ApiResponse<CandidateApplicationResponse> withdraw(@AuthenticationPrincipal AuthUser principal,
															  @PathVariable Long id) {
		return ApiResponse.success(candidateApplicationService.withdraw(principal.id(), id),
				"Rút đơn ứng tuyển thành công.");
	}

	@GetMapping("/{id}/history")
	public ApiResponse<List<ApplicationHistoryResponse>> history(@AuthenticationPrincipal AuthUser principal,
																 @PathVariable Long id) {
		return ApiResponse.success(candidateApplicationService.history(principal.id(), id),
				"Lấy lịch sử đơn ứng tuyển thành công.");
	}
}
