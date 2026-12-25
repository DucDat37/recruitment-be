package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.company.CompanyMemberResponse;
import com.example.recruitment.dto.company.UpdateMemberRoleRequest;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.CompanyMemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Members of the caller's company and their roles (UC-11). */
@RestController
@RequestMapping("/api/companies/me/members")
@RequiredArgsConstructor
public class CompanyMemberController {

	private final CompanyMemberService companyMemberService;

	@GetMapping
	public ApiResponse<List<CompanyMemberResponse>> list(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(companyMemberService.list(principal.id()),
				"Lấy danh sách thành viên công ty thành công.");
	}

	@PatchMapping("/{userId}/role")
	public ApiResponse<CompanyMemberResponse> updateRole(@AuthenticationPrincipal AuthUser principal,
														 @PathVariable Long userId,
														 @Valid @RequestBody UpdateMemberRoleRequest body) {
		return ApiResponse.success(companyMemberService.updateRole(principal.id(), userId, body),
				"Đã đổi vai trò của thành viên.");
	}
}
