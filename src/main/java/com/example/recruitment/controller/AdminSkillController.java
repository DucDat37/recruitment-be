package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.skill.SkillAliasRequest;
import com.example.recruitment.dto.skill.SkillRequest;
import com.example.recruitment.dto.skill.SkillResponse;
import com.example.recruitment.service.SkillService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Skill dictionary management for administrators (UC-08). Access is restricted to ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/skills")
@RequiredArgsConstructor
public class AdminSkillController {

	private final SkillService skillService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<SkillResponse> create(@Valid @RequestBody SkillRequest request) {
		return ApiResponse.success(skillService.create(request), "Tạo kỹ năng thành công.");
	}

	@PutMapping("/{id}")
	public ApiResponse<SkillResponse> update(@PathVariable Long id, @Valid @RequestBody SkillRequest request) {
		return ApiResponse.success(skillService.update(id, request), "Cập nhật kỹ năng thành công.");
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@PathVariable Long id) {
		skillService.delete(id);
		return ApiResponse.success("Xóa kỹ năng thành công.");
	}

	@PostMapping("/{id}/aliases")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<SkillResponse> addAlias(@PathVariable Long id, @Valid @RequestBody SkillAliasRequest request) {
		return ApiResponse.success(skillService.addAlias(id, request), "Thêm bí danh thành công.");
	}

	@DeleteMapping("/{id}/aliases/{aliasId}")
	public ApiResponse<Void> deleteAlias(@PathVariable Long id, @PathVariable Long aliasId) {
		skillService.deleteAlias(id, aliasId);
		return ApiResponse.success("Xóa bí danh thành công.");
	}
}
