package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.evaluation.EvaluationResponse;
import com.example.recruitment.service.EvaluationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Offline evaluation of the matching model (UC-51). Access is restricted to ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/evaluation")
@RequiredArgsConstructor
public class AdminEvaluationController {

	private final EvaluationService evaluationService;

	@GetMapping
	public ApiResponse<EvaluationResponse> get(@RequestParam(required = false) Long modelVersionId,
											   @RequestParam(required = false) Integer k) {
		return ApiResponse.success(evaluationService.get(modelVersionId, k), "Lấy số liệu đánh giá thành công.");
	}
}
