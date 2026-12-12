package com.example.recruitment.dto.notification;

import com.example.recruitment.entity.Notification;
import com.example.recruitment.entity.enums.NotificationType;

import java.time.LocalDateTime;
import java.util.Map;

/** One in-app notification of the current user (UC-43). {@code readAt} is null while unread. */
public record NotificationResponse(
		Long id,
		NotificationType type,
		String title,
		String body,
		Map<String, Object> payload,
		LocalDateTime readAt,
		LocalDateTime createdAt
) {

	public static NotificationResponse from(Notification notification) {
		return new NotificationResponse(notification.getId(), notification.getType(), notification.getTitle(),
				notification.getBody(), notification.getPayload(), notification.getReadAt(),
				notification.getCreatedAt());
	}
}
