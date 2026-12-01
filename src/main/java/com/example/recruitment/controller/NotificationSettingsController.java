package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.dto.notification.NotificationSettingsResponse;
import com.example.recruitment.dto.notification.UpdateNotificationSettingsRequest;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.NotificationPreferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Notification settings of the current user (UC-14). Open to every authenticated role. */
@RestController
@RequestMapping("/api/me/notification-settings")
@RequiredArgsConstructor
public class NotificationSettingsController {

	private final NotificationPreferenceService notificationPreferenceService;

	@GetMapping
	public ApiResponse<NotificationSettingsResponse> getMine(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(notificationPreferenceService.getMine(principal.id()),
				"Lấy cài đặt thông báo thành công.");
	}

	@PutMapping
	public ApiResponse<NotificationSettingsResponse> upsertMine(@AuthenticationPrincipal AuthUser principal,
																@Valid @RequestBody UpdateNotificationSettingsRequest request) {
		return ApiResponse.success(notificationPreferenceService.upsertMine(principal.id(), request),
				"Lưu cài đặt thông báo thành công.");
	}
}
