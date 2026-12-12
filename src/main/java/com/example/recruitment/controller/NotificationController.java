package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.notification.NotificationResponse;
import com.example.recruitment.dto.notification.ReadAllResponse;
import com.example.recruitment.dto.notification.UnreadCountResponse;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The current user's in-app notifications (UC-43). Open to every signed-in role. */
@RestController
@RequestMapping("/api/me/notifications")
@RequiredArgsConstructor
public class NotificationController {

	private final NotificationService notificationService;

	@GetMapping
	public ApiResponse<PageResponse<NotificationResponse>> list(@AuthenticationPrincipal AuthUser principal,
																@RequestParam(defaultValue = "false") boolean unread,
																@RequestParam(defaultValue = "0") int page,
																@RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(notificationService.list(principal.id(), unread, page, size),
				"Lấy danh sách thông báo thành công.");
	}

	@GetMapping("/unread-count")
	public ApiResponse<UnreadCountResponse> unreadCount(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(notificationService.unreadCount(principal.id()),
				"Lấy số thông báo chưa đọc thành công.");
	}

	@PatchMapping("/{id}/read")
	public ApiResponse<NotificationResponse> markRead(@AuthenticationPrincipal AuthUser principal,
													  @PathVariable Long id) {
		return ApiResponse.success(notificationService.markRead(principal.id(), id),
				"Đánh dấu thông báo đã đọc thành công.");
	}

	@PatchMapping("/read-all")
	public ApiResponse<ReadAllResponse> markAllRead(@AuthenticationPrincipal AuthUser principal) {
		return ApiResponse.success(notificationService.markAllRead(principal.id()),
				"Đánh dấu tất cả thông báo đã đọc thành công.");
	}
}
