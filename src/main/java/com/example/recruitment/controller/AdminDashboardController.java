package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.dashboard.AdminDashboardResponse;
import com.example.recruitment.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Statistics for administrators (UC-52). Access is restricted to ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

	private final DashboardService dashboardService;

	@GetMapping
	public ApiResponse<AdminDashboardResponse> get() {
		return ApiResponse.success(dashboardService.admin(), "Lấy thống kê hệ thống thành công.");
	}
}
