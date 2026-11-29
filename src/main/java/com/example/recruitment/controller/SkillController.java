package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.skill.SkillResponse;
import com.example.recruitment.service.SkillService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Public search over the skill dictionary (UC-08). */
@RestController
@RequestMapping("/api/skills")
@RequiredArgsConstructor
public class SkillController {

	private final SkillService skillService;

	@GetMapping
	public ApiResponse<List<SkillResponse>> search(
			@RequestParam(required = false) String q,
			@RequestParam(required = false) Integer limit) {
		return ApiResponse.success(skillService.search(q, limit), "Tìm kỹ năng thành công.");
	}
}
