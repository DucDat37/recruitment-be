package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.job.ChangeJobStatusRequest;
import com.example.recruitment.dto.job.JobRequest;
import com.example.recruitment.dto.job.RecruiterJobResponse;
import com.example.recruitment.dto.job.RecruiterJobSummaryResponse;
import com.example.recruitment.dto.job.UpdateJobSkillsRequest;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.RecruiterJobService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Job postings of the caller's company (UC-23 to UC-25). Access is restricted to RECRUITER by SecurityConfig. */
@RestController
@RequestMapping("/api/recruiter/jobs")
@RequiredArgsConstructor
public class RecruiterJobController {

	private final RecruiterJobService recruiterJobService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<RecruiterJobResponse> create(@AuthenticationPrincipal AuthUser principal,
													@Valid @RequestBody JobRequest request) {
		return ApiResponse.success(recruiterJobService.create(principal.id(), request),
				"Tạo tin tuyển dụng thành công.");
	}

	@GetMapping
	public ApiResponse<PageResponse<RecruiterJobSummaryResponse>> list(@AuthenticationPrincipal AuthUser principal,
																	   @RequestParam(required = false) JobStatus status,
																	   @RequestParam(defaultValue = "false") boolean mine,
																	   @RequestParam(defaultValue = "0") int page,
																	   @RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(recruiterJobService.list(principal.id(), status, mine, page, size),
				"Lấy danh sách tin tuyển dụng thành công.");
	}

	@GetMapping("/{id}")
	public ApiResponse<RecruiterJobResponse> get(@AuthenticationPrincipal AuthUser principal, @PathVariable Long id) {
		return ApiResponse.success(recruiterJobService.get(principal.id(), id), "Lấy tin tuyển dụng thành công.");
	}

	@PutMapping("/{id}")
	public ApiResponse<RecruiterJobResponse> update(@AuthenticationPrincipal AuthUser principal, @PathVariable Long id,
													@Valid @RequestBody JobRequest request) {
		return ApiResponse.success(recruiterJobService.update(principal.id(), id, request),
				"Cập nhật tin tuyển dụng thành công.");
	}

	@PutMapping("/{id}/skills")
	public ApiResponse<RecruiterJobResponse> updateSkills(@AuthenticationPrincipal AuthUser principal,
														  @PathVariable Long id,
														  @Valid @RequestBody UpdateJobSkillsRequest request) {
		return ApiResponse.success(recruiterJobService.updateSkills(principal.id(), id, request),
				"Cập nhật kỹ năng của tin thành công.");
	}

	@PatchMapping("/{id}/status")
	public ApiResponse<RecruiterJobResponse> changeStatus(@AuthenticationPrincipal AuthUser principal,
														  @PathVariable Long id,
														  @Valid @RequestBody ChangeJobStatusRequest request) {
		String message = switch (request.action()) {
			case PUBLISH -> "Đăng tin thành công.";
			case PAUSE -> "Tạm dừng tin thành công.";
			case CLOSE -> "Đóng tin thành công.";
		};
		return ApiResponse.success(recruiterJobService.changeStatus(principal.id(), id, request), message);
	}
}
