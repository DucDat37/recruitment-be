package com.example.recruitment.service;

import com.example.recruitment.dto.notification.NotificationSettingsResponse;
import com.example.recruitment.dto.notification.UpdateNotificationSettingsRequest;
import com.example.recruitment.entity.NotificationPreference;
import com.example.recruitment.repository.NotificationPreferenceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceServiceTest {

	private static final Long USER_ID = 21L;

	@Mock
	private NotificationPreferenceRepository notificationPreferenceRepository;

	@InjectMocks
	private NotificationPreferenceService notificationPreferenceService;

	private void givenSaveReturnsArgument() {
		when(notificationPreferenceRepository.saveAndFlush(any(NotificationPreference.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Test
	void getMineWithoutSettingsReturnsEverythingOnWithoutSaving() {
		when(notificationPreferenceRepository.findById(USER_ID)).thenReturn(Optional.empty());

		NotificationSettingsResponse response = notificationPreferenceService.getMine(USER_ID);

		assertThat(response.emailEnabled()).isTrue();
		assertThat(response.inAppEnabled()).isTrue();
		assertThat(response.jobRecommendationsEnabled()).isTrue();
		assertThat(response.updatedAt()).isNull();
		verify(notificationPreferenceRepository, never()).saveAndFlush(any());
	}

	@Test
	void getMineReturnsSavedSettings() {
		NotificationPreference stored = new NotificationPreference(USER_ID);
		stored.setEmailEnabled(false);
		when(notificationPreferenceRepository.findById(USER_ID)).thenReturn(Optional.of(stored));

		NotificationSettingsResponse response = notificationPreferenceService.getMine(USER_ID);

		assertThat(response.emailEnabled()).isFalse();
		assertThat(response.inAppEnabled()).isTrue();
	}

	@Test
	void upsertMineCreatesSettingsOnFirstCall() {
		when(notificationPreferenceRepository.findById(USER_ID)).thenReturn(Optional.empty());
		givenSaveReturnsArgument();

		NotificationSettingsResponse response = notificationPreferenceService.upsertMine(USER_ID,
				new UpdateNotificationSettingsRequest(true, false, false));

		ArgumentCaptor<NotificationPreference> saved = ArgumentCaptor.forClass(NotificationPreference.class);
		verify(notificationPreferenceRepository).saveAndFlush(saved.capture());
		assertThat(saved.getValue().getUserId()).isEqualTo(USER_ID);
		assertThat(saved.getValue().isNew()).isTrue();
		assertThat(response.emailEnabled()).isTrue();
		assertThat(response.inAppEnabled()).isFalse();
		assertThat(response.jobRecommendationsEnabled()).isFalse();
	}

	@Test
	void upsertMineReplacesExistingSettings() {
		NotificationPreference existing = new NotificationPreference(USER_ID);
		existing.setInAppEnabled(false);
		when(notificationPreferenceRepository.findById(USER_ID)).thenReturn(Optional.of(existing));
		givenSaveReturnsArgument();

		notificationPreferenceService.upsertMine(USER_ID, new UpdateNotificationSettingsRequest(false, true, true));

		verify(notificationPreferenceRepository).saveAndFlush(existing);
		assertThat(existing.isEmailEnabled()).isFalse();
		assertThat(existing.isInAppEnabled()).isTrue();
		assertThat(existing.isJobRecommendationsEnabled()).isTrue();
	}
}
