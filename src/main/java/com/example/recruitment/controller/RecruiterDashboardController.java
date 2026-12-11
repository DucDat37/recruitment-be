package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.dashboard.RecruiterDashboardResponse;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Statistics of the recruiter's own postings (UC-52). */
@RestController
@RequestMapping("/api/recruiter/dashboard")
@RequiredArgsConstructor
public class RecruiterDashboardController {

	private final DashboardService dashboardService;

	@GetMapping
	public ApiResponse<RecruiterDashboardResponse> get(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(dashboardService.recruiter(principal.id()),
				"Lấy thống kê nhà tuyển dụng thành công.");
	}
}
