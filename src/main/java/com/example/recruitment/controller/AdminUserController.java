package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.admin.AdminUserResponse;
import com.example.recruitment.dto.admin.UpdateUserStatusRequest;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.entity.enums.UserStatus;
import com.example.recruitment.service.AdminUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

	private final AdminUserService adminUserService;

	@GetMapping
	public ApiResponse<PageResponse<AdminUserResponse>> search(
			@RequestParam(required = false) UserRole role,
			@RequestParam(required = false) UserStatus status,
			@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(adminUserService.search(role, status, q, page, size),
				"Lấy danh sách người dùng thành công.");
	}

	@PatchMapping("/{userId}/status")
	public ApiResponse<Void> updateStatus(@PathVariable Long userId,
										  @Valid @RequestBody UpdateUserStatusRequest request) {
		adminUserService.updateStatus(userId, request.status());
		return ApiResponse.success("Cập nhật trạng thái tài khoản thành công.");
	}
}
