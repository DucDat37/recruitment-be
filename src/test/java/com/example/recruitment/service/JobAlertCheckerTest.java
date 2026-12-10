package com.example.recruitment.service;

import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.JobAlert;
import com.example.recruitment.entity.JobAlertFilters;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.JobAlertFrequency;
import com.example.recruitment.entity.enums.NotificationType;
import com.example.recruitment.entity.enums.UserStatus;
import com.example.recruitment.repository.ApplicationRepository;
import com.example.recruitment.repository.JobAlertRepository;
import com.example.recruitment.repository.JobSearchFilter;
import com.example.recruitment.repository.JobSearchRepository;
import com.example.recruitment.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobAlertCheckerTest {

	private static final Long ALERT_ID = 11L;
	private static final Long CANDIDATE_ID = 5L;
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);
	private static final LocalDateTime OLD = NOW.minusDays(1);
	private static final JobAlertFilters JAVA = new JobAlertFilters("java", null, null, null, null, null, null, null, null);
	private static final JobSearchFilter FILTER = new JobSearchFilter(List.of(), null, null, null, null, null, "VND",
			List.of(), List.of());

	@Mock
	private JobAlertRepository alertRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private PublicJobService publicJobService;

	@Mock
	private JobSearchRepository jobSearchRepository;

	@Mock
	private ApplicationRepository applicationRepository;

	@Mock
	private NotificationService notificationService;

	@Mock
	private NotificationEmailSender emailSender;

	private JobAlertChecker checker;

	@BeforeEach
	void setUp() {
		checker = new JobAlertChecker(alertRepository, userRepository, publicJobService, jobSearchRepository,
				applicationRepository, notificationService, emailSender);
	}

	@Test
	void notifiesNewMatchingJobsAndSkipsAppliedOnes() {
		JobAlert alert = dueAlert();
		stubAlertAndActiveCandidate(alert);
		Job first = job(101L);
		Job second = job(102L);
		when(publicJobService.toFilter(any())).thenReturn(FILTER);
		when(jobSearchRepository.searchPublic(eq(FILTER), eq(NOW), eq(OLD), any()))
				.thenReturn(new PageImpl<>(List.of(first, second)));
		when(applicationRepository.findAppliedJobIds(eq(CANDIDATE_ID), anyCollection())).thenReturn(List.of(102L));

		checker.check(ALERT_ID, NOW);

		verify(notificationService).record(eq(List.of(CANDIDATE_ID)), eq(NotificationType.JOB_ALERT),
				anyString(), anyString(), isNull(),
				argThat(payload -> Integer.valueOf(1).equals(payload.get("total"))
						&& List.of(101L).equals(payload.get("jobIds"))));
		assertThat(alert.getLastCheckedAt()).isEqualTo(NOW);
	}

	@Test
	void readsEveryBatchOfNewJobs() {
		JobAlert alert = dueAlert();
		stubAlertAndActiveCandidate(alert);
		Job first = job(101L);
		Job second = job(102L);
		Job third = job(103L);
		when(publicJobService.toFilter(any())).thenReturn(FILTER);
		when(jobSearchRepository.searchPublic(eq(FILTER), eq(NOW), eq(OLD), any()))
				.thenReturn(new PageImpl<>(List.of(first, second), PageRequest.of(0, 2), 3),
						new PageImpl<>(List.of(third), PageRequest.of(1, 2), 3));
		when(applicationRepository.findAppliedJobIds(eq(CANDIDATE_ID), anyCollection())).thenReturn(List.of());

		checker.check(ALERT_ID, NOW);

		verify(notificationService).record(eq(List.of(CANDIDATE_ID)), eq(NotificationType.JOB_ALERT),
				anyString(), anyString(), isNull(),
				argThat(payload -> Integer.valueOf(3).equals(payload.get("total"))
						&& List.of(101L, 102L, 103L).equals(payload.get("jobIds"))));
	}

	@Test
	void staysSilentWhenNothingIsNew() {
		JobAlert alert = dueAlert();
		stubAlertAndActiveCandidate(alert);
		when(publicJobService.toFilter(any())).thenReturn(FILTER);
		when(jobSearchRepository.searchPublic(eq(FILTER), eq(NOW), eq(OLD), any()))
				.thenReturn(new PageImpl<>(List.of()));

		checker.check(ALERT_ID, NOW);

		verify(notificationService, never()).record(any(), any(), any(), any(), any(), any());
		assertThat(alert.getLastCheckedAt()).isEqualTo(NOW);
	}

	@Test
	void skipsAlertsOfInactiveCandidates() {
		JobAlert alert = dueAlert();
		when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));
		User candidate = mock(User.class);
		when(candidate.getStatus()).thenReturn(UserStatus.DISABLED);
		when(userRepository.findById(CANDIDATE_ID)).thenReturn(Optional.of(candidate));

		checker.check(ALERT_ID, NOW);

		verify(jobSearchRepository, never()).searchPublic(any(), any(), any(), any());
		assertThat(alert.getLastCheckedAt()).isEqualTo(OLD);
	}

	@Test
	void skipsDisabledAlerts() {
		JobAlert alert = dueAlert();
		alert.setEnabled(false);
		when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));

		checker.check(ALERT_ID, NOW);

		verify(userRepository, never()).findById(any());
		assertThat(alert.getLastCheckedAt()).isEqualTo(OLD);
	}

	private static JobAlert dueAlert() {
		JobAlert alert = new JobAlert(CANDIDATE_ID, "Java", JAVA, JobAlertFrequency.DAILY, OLD);
		ReflectionTestUtils.setField(alert, "id", ALERT_ID);
		return alert;
	}

	private void stubAlertAndActiveCandidate(JobAlert alert) {
		when(alertRepository.findById(ALERT_ID)).thenReturn(Optional.of(alert));
		User candidate = mock(User.class);
		when(candidate.getStatus()).thenReturn(UserStatus.ACTIVE);
		when(userRepository.findById(CANDIDATE_ID)).thenReturn(Optional.of(candidate));
	}

	private static Job job(Long id) {
		Job job = mock(Job.class);
		when(job.getId()).thenReturn(id);
		return job;
	}
}
