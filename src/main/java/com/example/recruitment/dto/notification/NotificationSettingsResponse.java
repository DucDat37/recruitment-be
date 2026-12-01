package com.example.recruitment.dto.notification;

import com.example.recruitment.entity.NotificationPreference;

import java.time.LocalDateTime;

/** Notification settings of the current user (UC-14). {@code updatedAt} is null while nothing has been saved. */
public record NotificationSettingsResponse(
		boolean emailEnabled,
		boolean inAppEnabled,
		boolean jobRecommendationsEnabled,
		LocalDateTime updatedAt
) {

	/** Every switch is on until the user saves their settings, matching the column defaults. */
	public static NotificationSettingsResponse defaults() {
		return new NotificationSettingsResponse(true, true, true, null);
	}

	public static NotificationSettingsResponse from(NotificationPreference preference) {
		return new NotificationSettingsResponse(preference.isEmailEnabled(), preference.isInAppEnabled(),
				preference.isJobRecommendationsEnabled(), preference.getUpdatedAt());
	}
}
