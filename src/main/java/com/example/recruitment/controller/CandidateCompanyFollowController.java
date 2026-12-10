package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.interaction.CompanyFollowResponse;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.CompanyFollowService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The companies a candidate follows (UC-39). Access is restricted to CANDIDATE by SecurityConfig. */
@RestController
@RequestMapping("/api/candidate/company-follows")
@RequiredArgsConstructor
public class CandidateCompanyFollowController {

	private final CompanyFollowService companyFollowService;

	@PostMapping("/{companyId}")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<CompanyFollowResponse> follow(@AuthenticationPrincipal AuthUser principal,
													 @PathVariable Long companyId) {
		return ApiResponse.success(companyFollowService.follow(principal.id(), companyId),
				"Theo dõi công ty thành công.");
	}

	@DeleteMapping("/{companyId}")
	public ApiResponse<Void> unfollow(@AuthenticationPrincipal AuthUser principal, @PathVariable Long companyId) {
		companyFollowService.unfollow(principal.id(), companyId);
		return ApiResponse.success("Bỏ theo dõi công ty thành công.");
	}

	@GetMapping
	public ApiResponse<PageResponse<CompanyFollowResponse>> list(@AuthenticationPrincipal AuthUser principal,
																 @RequestParam(defaultValue = "0") int page,
																 @RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(companyFollowService.list(principal.id(), page, size),
				"Lấy danh sách công ty đang theo dõi thành công.");
	}
}
