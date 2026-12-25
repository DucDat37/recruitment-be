package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.recruiter.CompanySummaryResponse;
import com.example.recruitment.dto.recruiter.CreateJoinRequestRequest;
import com.example.recruitment.dto.recruiter.JoinRequestResponse;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.JoinRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Recruiter side of company join requests (UC-11). Access is restricted to RECRUITER by SecurityConfig. */
@RestController
@RequestMapping("/api/recruiter")
@RequiredArgsConstructor
public class RecruiterJoinRequestController {

	private final JoinRequestService joinRequestService;

	@GetMapping("/companies")
	public ApiResponse<List<CompanySummaryResponse>> searchCompanies(@RequestParam(required = false) String q,
																	 @RequestParam(required = false) Integer limit) {
		return ApiResponse.success(joinRequestService.searchCompanies(q, limit), "Tìm công ty thành công.");
	}

	@PostMapping("/join-requests")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<JoinRequestResponse> create(@AuthenticationPrincipal AuthUser principal,
												   @Valid @RequestBody CreateJoinRequestRequest request) {
		return ApiResponse.success(joinRequestService.create(principal.id(), request),
				"Gửi yêu cầu gia nhập công ty thành công. Đang chờ chủ sở hữu hoặc quản lý công ty duyệt.");
	}

	@GetMapping("/join-requests")
	public ApiResponse<List<JoinRequestResponse>> listMine(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(joinRequestService.listMine(principal.id()),
				"Lấy danh sách yêu cầu gia nhập thành công.");
	}

	@PostMapping("/join-requests/{id}/cancel")
	public ApiResponse<JoinRequestResponse> cancel(@AuthenticationPrincipal AuthUser principal,
												   @PathVariable Long id) {
		return ApiResponse.success(joinRequestService.cancel(principal.id(), id),
				"Huỷ yêu cầu gia nhập thành công.");
	}
}
