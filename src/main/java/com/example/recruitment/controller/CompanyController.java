package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.company.CompanyResponse;
import com.example.recruitment.dto.company.CreateCompanyRequest;
import com.example.recruitment.dto.company.UpdateCompanyRequest;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.CompanyLogoService;
import com.example.recruitment.service.CompanyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Company registration and management for recruiters (UC-09). Access is restricted to RECRUITER by SecurityConfig. */
@RestController
@RequestMapping("/api/companies")
@RequiredArgsConstructor
public class CompanyController {

	private final CompanyService companyService;
	private final CompanyLogoService companyLogoService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<CompanyResponse> create(@AuthenticationPrincipal AuthUser principal,
											   @Valid @RequestBody CreateCompanyRequest request) {
		return ApiResponse.success(companyService.create(principal.id(), request),
				"Đăng ký công ty thành công. Công ty đang chờ quản trị viên duyệt.");
	}

	@GetMapping("/me")
	public ApiResponse<CompanyResponse> getMine(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(companyService.getMine(principal.id()), "Lấy thông tin công ty thành công.");
	}

	@PutMapping("/me")
	public ApiResponse<CompanyResponse> updateMine(@AuthenticationPrincipal AuthUser principal,
												   @Valid @RequestBody UpdateCompanyRequest request) {
		return ApiResponse.success(companyService.updateMine(principal.id(), request),
				"Cập nhật thông tin công ty thành công.");
	}

	/** Replaces the company logo. The form field is {@code file}: PNG, JPG or WebP, at most 2 MB. */
	@PutMapping(value = "/me/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ApiResponse<CompanyResponse> updateLogo(@AuthenticationPrincipal AuthUser principal,
												   @RequestPart(value = "file", required = false) MultipartFile file) {
		return ApiResponse.success(companyLogoService.updateLogo(principal.id(), file),
				"Cập nhật logo công ty thành công.");
	}
}
