package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.ai.AiJobBulkRetryResponse;
import com.example.recruitment.dto.ai.AiJobResponse;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.AdminAiJobService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** AI task queue for administrators (UC-49). Access is restricted to ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/ai-jobs")
@RequiredArgsConstructor
public class AdminAiJobController {

	private final AdminAiJobService adminAiJobService;

	@GetMapping
	public ApiResponse<PageResponse<AiJobResponse>> search(
			@RequestParam(required = false) AiJobStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(adminAiJobService.search(status, page, size), "Lấy danh sách tác vụ AI thành công.");
	}

	@PostMapping("/retry-failed")
	public ApiResponse<AiJobBulkRetryResponse> retryAllFailed(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(adminAiJobService.retryAllFailed(principal.id()),
				"Đã đưa các tác vụ lỗi vào hàng đợi chạy lại.");
	}

	@PostMapping("/{id}/retry")
	public ApiResponse<AiJobResponse> retry(@AuthenticationPrincipal AuthUser principal,
											@PathVariable String id) {
		return ApiResponse.success(adminAiJobService.retry(principal.id(), id), "Đã đưa tác vụ vào hàng đợi chạy lại.");
	}
}
