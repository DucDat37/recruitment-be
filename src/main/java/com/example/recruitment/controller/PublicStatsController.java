package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.dashboard.PublicStatsResponse;
import com.example.recruitment.service.PublicStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Market statistics without login (UC-52, plan P11-9). */
@RestController
@RequestMapping("/api/public/stats")
@RequiredArgsConstructor
public class PublicStatsController {

	private final PublicStatsService publicStatsService;

	@GetMapping
	public ApiResponse<PublicStatsResponse> get() {
		return ApiResponse.success(publicStatsService.stats(), "Lấy thống kê thị trường thành công.");
	}
}
