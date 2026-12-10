package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.interaction.SavedJobResponse;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.SavedJobService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The candidate's saved jobs (UC-39). Access is restricted to CANDIDATE by SecurityConfig. */
@RestController
@RequestMapping("/api/candidate/saved-jobs")
@RequiredArgsConstructor
public class CandidateSavedJobController {

	private final SavedJobService savedJobService;

	@PostMapping("/{jobId}")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<SavedJobResponse> save(@AuthenticationPrincipal AuthUser principal,
											  @PathVariable Long jobId) {
		return ApiResponse.success(savedJobService.save(principal.id(), jobId),
				"Lưu tin tuyển dụng thành công.");
	}

	@DeleteMapping("/{jobId}")
	public ApiResponse<Void> unsave(@AuthenticationPrincipal AuthUser principal, @PathVariable Long jobId) {
		savedJobService.unsave(principal.id(), jobId);
		return ApiResponse.success("Bỏ lưu tin tuyển dụng thành công.");
	}

	@GetMapping
	public ApiResponse<PageResponse<SavedJobResponse>> list(@AuthenticationPrincipal AuthUser principal,
															@RequestParam(defaultValue = "0") int page,
															@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(savedJobService.list(principal.id(), page, size),
				"Lấy danh sách tin đã lưu thành công.");
	}
}
