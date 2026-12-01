package com.example.recruitment.dto.notification;

import jakarta.validation.constraints.NotNull;

/** Payload for replacing the caller's notification settings. All three switches are required. */
public record UpdateNotificationSettingsRequest(
		@NotNull(message = "Vui lòng chọn bật hoặc tắt thông báo qua email")
		Boolean emailEnabled,

		@NotNull(message = "Vui lòng chọn bật hoặc tắt thông báo trong ứng dụng")
		Boolean inAppEnabled,

		@NotNull(message = "Vui lòng chọn bật hoặc tắt gợi ý việc làm")
		Boolean jobRecommendationsEnabled
) {
}
