package com.example.recruitment.service;

import com.example.recruitment.dto.notification.NotificationSettingsResponse;
import com.example.recruitment.dto.notification.UpdateNotificationSettingsRequest;
import com.example.recruitment.entity.NotificationPreference;
import com.example.recruitment.repository.NotificationPreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notification settings of the current user, for every role (UC-14).
 *
 * <p>{@code emailEnabled} is applied where business emails pick their recipients
 * ({@code RecruiterProfileRepository.findNotifiableMemberEmails}, {@code UserRepository.findNotifiableEmail}).
 * Security emails such as the verification code and password reset are always sent. {@code inAppEnabled} and
 * {@code jobRecommendationsEnabled} are stored for in-app notifications and job recommendations, which do not
 * exist yet.</p>
 */
@Service
@RequiredArgsConstructor
public class NotificationPreferenceService {

	private final NotificationPreferenceRepository notificationPreferenceRepository;

	@Transactional(readOnly = true)
	public NotificationSettingsResponse getMine(Long userId) {
		return notificationPreferenceRepository.findById(userId)
				.map(NotificationSettingsResponse::from)
				.orElseGet(NotificationSettingsResponse::defaults);
	}

	/** Creates the settings on the first call and replaces them afterwards. */
	@Transactional
	public NotificationSettingsResponse upsertMine(Long userId, UpdateNotificationSettingsRequest request) {
		NotificationPreference preference = notificationPreferenceRepository.findById(userId)
				.orElseGet(() -> new NotificationPreference(userId));
		preference.setEmailEnabled(request.emailEnabled());
		preference.setInAppEnabled(request.inAppEnabled());
		preference.setJobRecommendationsEnabled(request.jobRecommendationsEnabled());
		return NotificationSettingsResponse.from(notificationPreferenceRepository.saveAndFlush(preference));
	}
}
