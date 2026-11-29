package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.admin.AdminCompanyResponse;
import com.example.recruitment.dto.admin.UpdateCompanyStatusRequest;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.AdminCompanyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Company review for administrators (UC-10). Access is restricted to ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/companies")
@RequiredArgsConstructor
public class AdminCompanyController {

	private final AdminCompanyService adminCompanyService;

	@GetMapping
	public ApiResponse<PageResponse<AdminCompanyResponse>> search(
			@RequestParam(required = false) CompanyStatus status,
			@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(adminCompanyService.search(status, q, page, size),
				"Lấy danh sách công ty thành công.");
	}

	@GetMapping("/{id}")
	public ApiResponse<AdminCompanyResponse> get(@PathVariable Long id) {
		return ApiResponse.success(adminCompanyService.get(id), "Lấy thông tin công ty thành công.");
	}

	@PatchMapping("/{id}/status")
	public ApiResponse<AdminCompanyResponse> updateStatus(@AuthenticationPrincipal AuthUser principal,
														  @PathVariable Long id,
														  @Valid @RequestBody UpdateCompanyStatusRequest request) {
		return ApiResponse.success(adminCompanyService.updateStatus(principal.id(), id, request),
				"Cập nhật trạng thái công ty thành công.");
	}
}
