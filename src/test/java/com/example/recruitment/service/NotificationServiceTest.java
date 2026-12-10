package com.example.recruitment.service;

import com.example.recruitment.dto.notification.ReadAllResponse;
import com.example.recruitment.entity.Notification;
import com.example.recruitment.entity.NotificationPreference;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.NotificationType;
import com.example.recruitment.entity.enums.UserStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.NotificationPreferenceRepository;
import com.example.recruitment.repository.NotificationRepository;
import com.example.recruitment.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);
	private static final Clock CLOCK = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

	@Mock
	private NotificationRepository notificationRepository;

	@Mock
	private NotificationPreferenceRepository preferenceRepository;

	@Mock
	private UserRepository userRepository;

	private NotificationService service;

	@BeforeEach
	void setUp() {
		service = new NotificationService(notificationRepository, preferenceRepository, userRepository, CLOCK);
	}

	@Test
	void recordStoresInAppAndReturnsEmailWhenBothAllowedAndNoSettingsRow() {
		User user = user(1L, UserStatus.ACTIVE, "a@example.com");
		when(userRepository.findAllById(List.of(1L))).thenReturn(List.of(user));
		when(preferenceRepository.findAllById(List.of(1L))).thenReturn(List.of());

		List<NotificationEmail> emails = service.record(List.of(1L), NotificationType.APPLICATION_STATUS_CHANGED,
				"Trạng thái đã đổi", "Nội dung", "http://localhost:5173/candidate/applications", Map.of());

		ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
		verify(notificationRepository).save(saved.capture());
		assertThat(saved.getValue().getUserId()).isEqualTo(1L);
		assertThat(saved.getValue().getType()).isEqualTo(NotificationType.APPLICATION_STATUS_CHANGED);
		assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
		assertThat(emails).hasSize(1);
		assertThat(emails.get(0).to()).isEqualTo("a@example.com");
		assertThat(emails.get(0).subject()).isEqualTo("Trạng thái đã đổi");
		assertThat(emails.get(0).body()).contains("http://localhost:5173/candidate/applications");
	}

	@Test
	void recordSkipsInactiveUsers() {
		User inactive = user(2L, UserStatus.DISABLED, "b@example.com");
		when(userRepository.findAllById(List.of(2L))).thenReturn(List.of(inactive));
		when(preferenceRepository.findAllById(List.of(2L))).thenReturn(List.of());

		List<NotificationEmail> emails = service.record(List.of(2L), NotificationType.JOB_ALERT, "Việc mới", "Nội dung",
				null, Map.of());

		assertThat(emails).isEmpty();
		verify(notificationRepository, never()).save(any());
	}

	@Test
	void recordSkipsInAppWhenSwitchedOffAndSendsEmailOnlyForEmailTypes() {
		NotificationPreference preference = new NotificationPreference(3L);
		preference.setInAppEnabled(false);
		User user = user(3L, UserStatus.ACTIVE, "c@example.com");
		when(userRepository.findAllById(List.of(3L))).thenReturn(List.of(user));
		when(preferenceRepository.findAllById(List.of(3L))).thenReturn(List.of(preference));

		List<NotificationEmail> emails = service.record(List.of(3L), NotificationType.APPLICATION_SUBMITTED,
				"Đơn mới", "Nội dung", null, Map.of());

		verify(notificationRepository, never()).save(any());
		assertThat(emails).isEmpty();
	}

	@Test
	void recordReturnsNoEmailWhenEmailSwitchedOff() {
		NotificationPreference preference = new NotificationPreference(4L);
		preference.setEmailEnabled(false);
		User user = user(4L, UserStatus.ACTIVE, "d@example.com");
		when(userRepository.findAllById(List.of(4L))).thenReturn(List.of(user));
		when(preferenceRepository.findAllById(List.of(4L))).thenReturn(List.of(preference));

		List<NotificationEmail> emails = service.record(List.of(4L), NotificationType.APPLICATION_STATUS_CHANGED,
				"Đã đổi", "Nội dung", null, Map.of());

		verify(notificationRepository).save(any(Notification.class));
		assertThat(emails).isEmpty();
	}

	@Test
	void markReadRejectsNotificationOfAnotherUser() {
		when(notificationRepository.findByIdAndUserId(9L, 1L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.markRead(1L, 9L))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("NOTIFICATION_NOT_FOUND");
				});
	}

	@Test
	void markReadKeepsTheFirstReadTime() {
		Notification notification = new Notification(1L, NotificationType.JOB_ALERT, "Việc mới", "Nội dung", null,
				NOW.minusDays(1));

		notification.markRead(NOW.minusHours(2));
		notification.markRead(NOW);

		assertThat(notification.getReadAt()).isEqualTo(NOW.minusHours(2));
	}

	@Test
	void markAllReadReturnsTheUpdatedCount() {
		when(notificationRepository.markAllRead(eq(1L), any())).thenReturn(3);

		ReadAllResponse response = service.markAllRead(1L);

		assertThat(response.updated()).isEqualTo(3);
	}

	private static User user(Long id, UserStatus status, String email) {
		User user = mock(User.class);
		when(user.getId()).thenReturn(id);
		when(user.getStatus()).thenReturn(status);
		lenient().when(user.getEmail()).thenReturn(email);
		return user;
	}
}
