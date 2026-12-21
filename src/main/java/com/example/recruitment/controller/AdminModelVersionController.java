package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.model.ModelVersionResponse;
import com.example.recruitment.dto.model.RegisterModelVersionRequest;
import com.example.recruitment.dto.model.UpdateModelVersionStatusRequest;
import com.example.recruitment.entity.enums.ModelTask;
import com.example.recruitment.entity.enums.ModelVersionStatus;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.ModelVersionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Model version registry for administrators (UC-48). Access is restricted to ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/model-versions")
@RequiredArgsConstructor
public class AdminModelVersionController {

	private final ModelVersionService modelVersionService;

	@GetMapping
	public ApiResponse<PageResponse<ModelVersionResponse>> search(
			@RequestParam(required = false) ModelTask task,
			@RequestParam(required = false) ModelVersionStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(modelVersionService.search(task, status, page, size),
				"Lấy danh sách phiên bản mô hình thành công.");
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ModelVersionResponse> register(@AuthenticationPrincipal AuthUser principal,
													  @Valid @RequestBody RegisterModelVersionRequest request) {
		return ApiResponse.success(modelVersionService.register(principal.id(), request),
				"Đăng ký phiên bản mô hình thành công.");
	}

	@PatchMapping("/{id}/status")
	public ApiResponse<ModelVersionResponse> changeStatus(@AuthenticationPrincipal AuthUser principal,
														  @PathVariable Long id,
														  @Valid @RequestBody UpdateModelVersionStatusRequest request) {
		return ApiResponse.success(modelVersionService.changeStatus(principal.id(), id, request),
				"Cập nhật trạng thái phiên bản mô hình thành công.");
	}
}
