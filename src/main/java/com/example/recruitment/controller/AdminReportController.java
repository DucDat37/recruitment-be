package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.report.ReportResponse;
import com.example.recruitment.dto.report.UpdateReportStatusRequest;
import com.example.recruitment.entity.enums.ReportStatus;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.ReportService;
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

/** Report handling for administrators (UC-45). Access is restricted to ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
public class AdminReportController {

	private final ReportService reportService;

	@GetMapping
	public ApiResponse<PageResponse<ReportResponse>> search(
			@RequestParam(required = false) ReportStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(reportService.search(status, page, size), "Lấy danh sách báo cáo thành công.");
	}

	@PatchMapping("/{id}")
	public ApiResponse<ReportResponse> handle(@AuthenticationPrincipal AuthUser principal,
											  @PathVariable Long id,
											  @Valid @RequestBody UpdateReportStatusRequest request) {
		return ApiResponse.success(reportService.handle(principal.id(), id, request),
				"Xử lý báo cáo thành công.");
	}
}
