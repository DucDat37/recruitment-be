package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.recommendation.RecommendationFeedbackRequest;
import com.example.recruitment.dto.recommendation.RecommendationListResponse;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.RecommendationFeedbackService;
import com.example.recruitment.service.RecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Job recommendations and feedback for the candidate (UC-31, UC-32). Access is restricted to CANDIDATE by SecurityConfig. */
@RestController
@RequestMapping("/api/me/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

	private final RecommendationService recommendationService;
	private final RecommendationFeedbackService feedbackService;

	@GetMapping
	public ApiResponse<RecommendationListResponse> getMine(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(recommendationService.getMine(principal.id()),
				"Lấy gợi ý việc làm thành công.");
	}

	@PostMapping("/feedback")
	public ApiResponse<Void> feedback(@AuthenticationPrincipal AuthUser principal,
									  @Valid @RequestBody RecommendationFeedbackRequest request) {
		feedbackService.record(principal.id(), request);
		return ApiResponse.success("Đã ghi nhận phản hồi.");
	}
}
