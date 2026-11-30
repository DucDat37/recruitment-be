package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.company.CompanyJoinRequestResponse;
import com.example.recruitment.dto.company.RejectJoinRequestRequest;
import com.example.recruitment.entity.enums.JoinRequestStatus;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.CompanyJoinRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Join requests sent to the caller's company, for its OWNER and ADMIN (UC-11). */
@RestController
@RequestMapping("/api/companies/me/join-requests")
@RequiredArgsConstructor
public class CompanyJoinRequestController {

	private final CompanyJoinRequestService companyJoinRequestService;

	@GetMapping
	public ApiResponse<PageResponse<CompanyJoinRequestResponse>> list(
			@AuthenticationPrincipal AuthUser principal,
			@RequestParam(required = false) JoinRequestStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(companyJoinRequestService.list(principal.id(), status, page, size),
				"Lấy danh sách yêu cầu gia nhập thành công.");
	}

	@PostMapping("/{id}/approve")
	public ApiResponse<CompanyJoinRequestResponse> approve(@AuthenticationPrincipal AuthUser principal,
														   @PathVariable Long id) {
		return ApiResponse.success(companyJoinRequestService.approve(principal.id(), id),
				"Đã chấp nhận yêu cầu gia nhập. Người gửi đã trở thành thành viên của công ty.");
	}

	@PostMapping("/{id}/reject")
	public ApiResponse<CompanyJoinRequestResponse> reject(@AuthenticationPrincipal AuthUser principal,
														  @PathVariable Long id,
														  @Valid @RequestBody(required = false) RejectJoinRequestRequest body) {
		return ApiResponse.success(companyJoinRequestService.reject(principal.id(), id, body),
				"Đã từ chối yêu cầu gia nhập.");
	}
}
