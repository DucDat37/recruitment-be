package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.setting.SystemSettingResponse;
import com.example.recruitment.dto.setting.UpdateSystemSettingRequest;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.SystemSettingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** System settings for administrators (UC-47). Access is restricted to ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/settings")
@RequiredArgsConstructor
public class AdminSystemSettingController {

	private final SystemSettingService systemSettingService;

	@GetMapping
	public ApiResponse<List<SystemSettingResponse>> list() {
		return ApiResponse.success(systemSettingService.list(), "Lấy cấu hình hệ thống thành công.");
	}

	@PutMapping("/{key}")
	public ApiResponse<SystemSettingResponse> update(@AuthenticationPrincipal AuthUser principal,
													 @PathVariable String key,
													 @Valid @RequestBody UpdateSystemSettingRequest request) {
		return ApiResponse.success(systemSettingService.update(principal.id(), key, request),
				"Cập nhật cấu hình thành công.");
	}
}
