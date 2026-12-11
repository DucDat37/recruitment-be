package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.audit.AuditLogResponse;
import com.example.recruitment.service.AdminAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Audit log for administrators (UC-46). Access is restricted to ADMIN by SecurityConfig. */
@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
public class AdminAuditLogController {

	private final AdminAuditLogService adminAuditLogService;

	@GetMapping
	public ApiResponse<PageResponse<AuditLogResponse>> search(
			@RequestParam(required = false) String entityType,
			@RequestParam(required = false) String entityId,
			@RequestParam(required = false) Long actorId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(adminAuditLogService.search(entityType, entityId, actorId, page, size),
				"Lấy nhật ký hoạt động thành công.");
	}
}
