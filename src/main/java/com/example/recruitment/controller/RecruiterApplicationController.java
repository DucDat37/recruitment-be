package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.application.ApplicationMatchResponse;
import com.example.recruitment.dto.application.ChangeApplicationStatusRequest;
import com.example.recruitment.dto.application.JobCandidateMatchResponse;
import com.example.recruitment.dto.application.RecruiterApplicationResponse;
import com.example.recruitment.dto.resume.ResumeFileResponse;
import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.RecruiterApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * Applications to the caller's jobs and the candidates who match them (UC-29, UC-36, UC-37). Access is restricted to
 * RECRUITER by SecurityConfig.
 */
@RestController
@RequestMapping("/api/recruiter")
@RequiredArgsConstructor
public class RecruiterApplicationController {

	private final RecruiterApplicationService recruiterApplicationService;

	@GetMapping("/jobs/{jobId}/applications")
	public ApiResponse<PageResponse<RecruiterApplicationResponse>> listForJob(@AuthenticationPrincipal AuthUser principal,
																			  @PathVariable Long jobId,
																			  @RequestParam(required = false) ApplicationStatus status,
																			  @RequestParam(defaultValue = "0") int page,
																			  @RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(recruiterApplicationService.listForJob(principal.id(), jobId, status, page, size),
				"Lấy danh sách đơn ứng tuyển thành công.");
	}

	@GetMapping("/jobs/{jobId}/matches")
	public ApiResponse<PageResponse<JobCandidateMatchResponse>> listMatches(@AuthenticationPrincipal AuthUser principal,
																			@PathVariable Long jobId,
																			@RequestParam(required = false) BigDecimal minScore,
																			@RequestParam(defaultValue = "0") int page,
																			@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(recruiterApplicationService.listMatches(principal.id(), jobId, minScore, page, size),
				"Lấy danh sách ứng viên phù hợp thành công.");
	}

	@PatchMapping("/applications/{id}/status")
	public ApiResponse<RecruiterApplicationResponse> changeStatus(@AuthenticationPrincipal AuthUser principal,
																  @PathVariable Long id,
																  @Valid @RequestBody ChangeApplicationStatusRequest request) {
		return ApiResponse.success(recruiterApplicationService.changeStatus(principal.id(), id, request),
				"Cập nhật trạng thái đơn ứng tuyển thành công.");
	}

	@GetMapping("/applications/{id}/match")
	public ApiResponse<ApplicationMatchResponse> getMatch(@AuthenticationPrincipal AuthUser principal,
														  @PathVariable Long id) {
		return ApiResponse.success(recruiterApplicationService.getMatch(principal.id(), id),
				"Lấy điểm phù hợp của đơn ứng tuyển thành công.");
	}

	@GetMapping("/applications/{id}/resume")
	public ApiResponse<ResumeFileResponse> getResumeLink(@AuthenticationPrincipal AuthUser principal,
														 @PathVariable Long id) {
		return ApiResponse.success(recruiterApplicationService.getResumeLink(principal.id(), id),
				"Tạo đường dẫn xem CV thành công.");
	}
}
