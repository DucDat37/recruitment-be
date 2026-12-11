package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.report.CreateReportRequest;
import com.example.recruitment.dto.report.ReportResponse;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Reporting of jobs, companies and users by signed-in users (UC-44). */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

	private final ReportService reportService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ReportResponse> create(@AuthenticationPrincipal AuthUser principal,
											  @Valid @RequestBody CreateReportRequest request) {
		return ApiResponse.success(reportService.create(principal.id(), request), "Gửi báo cáo thành công.");
	}
}
