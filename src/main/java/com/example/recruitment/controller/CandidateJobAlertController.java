package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.jobalert.CreateJobAlertRequest;
import com.example.recruitment.dto.jobalert.JobAlertResponse;
import com.example.recruitment.dto.jobalert.UpdateJobAlertRequest;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.JobAlertService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The candidate's job alerts (UC-41). Access is restricted to CANDIDATE by SecurityConfig. */
@RestController
@RequestMapping("/api/candidate/job-alerts")
@RequiredArgsConstructor
public class CandidateJobAlertController {

	private final JobAlertService jobAlertService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<JobAlertResponse> create(@AuthenticationPrincipal AuthUser principal,
												@Valid @RequestBody CreateJobAlertRequest request) {
		return ApiResponse.success(jobAlertService.create(principal.id(), request), "Tạo job alert thành công.");
	}

	@GetMapping
	public ApiResponse<List<JobAlertResponse>> list(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(jobAlertService.list(principal.id()), "Lấy danh sách job alert thành công.");
	}

	@PatchMapping("/{id}")
	public ApiResponse<JobAlertResponse> update(@AuthenticationPrincipal AuthUser principal, @PathVariable Long id,
												@Valid @RequestBody UpdateJobAlertRequest request) {
		return ApiResponse.success(jobAlertService.update(principal.id(), id, request),
				"Cập nhật job alert thành công.");
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser principal, @PathVariable Long id) {
		jobAlertService.delete(principal.id(), id);
		return ApiResponse.success("Xóa job alert thành công.");
	}
}
