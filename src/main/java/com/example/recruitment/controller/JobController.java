package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.job.JobSearchRequest;
import com.example.recruitment.dto.job.PublicJobDetailResponse;
import com.example.recruitment.dto.job.PublicJobSummaryResponse;
import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.ExperienceLevel;
import com.example.recruitment.entity.enums.WorkplaceType;
import com.example.recruitment.repository.JobSort;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.PublicJobService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * Public job search and job details (UC-27, UC-28), open to everyone by SecurityConfig. With a valid token the
 * caller is known, which lets a candidate's view be recorded; without one {@code principal} is null.
 */
@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

	private final PublicJobService publicJobService;

	/** {@code skillIds} may be repeated ({@code skillIds=1&skillIds=2}) or comma separated ({@code skillIds=1,2}). */
	@GetMapping
	public ApiResponse<PageResponse<PublicJobSummaryResponse>> search(
			@RequestParam(required = false) String keyword,
			@RequestParam(required = false) List<Long> skillIds,
			@RequestParam(required = false) String location,
			@RequestParam(required = false) EmploymentType employmentType,
			@RequestParam(required = false) WorkplaceType workplaceType,
			@RequestParam(required = false) ExperienceLevel experienceLevel,
			@RequestParam(required = false) BigDecimal salaryMin,
			@RequestParam(required = false) String salaryCurrency,
			@RequestParam(required = false) Long categoryId,
			@RequestParam(defaultValue = "NEWEST") JobSort sort,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		JobSearchRequest request = new JobSearchRequest(keyword, skillIds, location, employmentType, workplaceType,
				experienceLevel, salaryMin, salaryCurrency, categoryId, page, size);
		return ApiResponse.success(publicJobService.search(request, sort), "Tìm kiếm tin tuyển dụng thành công.");
	}

	@GetMapping("/{id}")
	public ApiResponse<PublicJobDetailResponse> get(@AuthenticationPrincipal AuthUser principal, @PathVariable Long id) {
		return ApiResponse.success(publicJobService.getDetail(id, principal), "Lấy tin tuyển dụng thành công.");
	}
}
