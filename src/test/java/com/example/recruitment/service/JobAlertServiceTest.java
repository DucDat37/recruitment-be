package com.example.recruitment.service;

import com.example.recruitment.dto.jobalert.CreateJobAlertRequest;
import com.example.recruitment.dto.jobalert.JobAlertResponse;
import com.example.recruitment.dto.jobalert.UpdateJobAlertRequest;
import com.example.recruitment.entity.JobAlert;
import com.example.recruitment.entity.JobAlertFilters;
import com.example.recruitment.entity.enums.JobAlertFrequency;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.JobAlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobAlertServiceTest {

	private static final Long CANDIDATE_ID = 5L;
	private static final Long ALERT_ID = 11L;
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);
	private static final LocalDateTime OLD = NOW.minusDays(2);
	private static final Clock CLOCK = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
	private static final JobAlertFilters JAVA = new JobAlertFilters("java", null, null, null, null, null, null, null, null);

	@Mock
	private JobAlertRepository alertRepository;

	@Mock
	private PublicJobService publicJobService;

	private JobAlertService service;

	@BeforeEach
	void setUp() {
		service = new JobAlertService(alertRepository, publicJobService, CLOCK);
	}

	@Test
	void createRejectsAnAlertOverTheLimit() {
		when(alertRepository.countByCandidateId(CANDIDATE_ID)).thenReturn(10L);

		assertThatThrownBy(() -> service.create(CANDIDATE_ID, new CreateJobAlertRequest("Java", JAVA, null)))
				.isInstanceOfSatisfying(ApiException.class, ex ->
						assertThat(ex.getCode()).isEqualTo("JOB_ALERT_LIMIT_REACHED"));
	}

	@Test
	void createRejectsFiltersWithoutAnyCondition() {
		when(alertRepository.countByCandidateId(CANDIDATE_ID)).thenReturn(0L);
		JobAlertFilters onlyCurrency = new JobAlertFilters(" ", null, null, null, null, null, null, "VND", null);

		assertThatThrownBy(() -> service.create(CANDIDATE_ID, new CreateJobAlertRequest("Trống", onlyCurrency, null)))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(ex.getCode()).isEqualTo("VALIDATION_ERROR");
				});
	}

	@Test
	void createStoresADailyAlertCheckedFromNow() {
		when(alertRepository.countByCandidateId(CANDIDATE_ID)).thenReturn(0L);
		when(alertRepository.save(any(JobAlert.class))).thenAnswer(invocation -> invocation.getArgument(0));

		JobAlertResponse response = service.create(CANDIDATE_ID, new CreateJobAlertRequest("  Java mới  ", JAVA, null));

		assertThat(response.name()).isEqualTo("Java mới");
		assertThat(response.frequency()).isEqualTo(JobAlertFrequency.DAILY);
		assertThat(response.enabled()).isTrue();
		assertThat(response.lastCheckedAt()).isEqualTo(NOW);
	}

	@Test
	void changingAnotherCandidatesAlertIsNotFound() {
		when(alertRepository.findByIdAndCandidateId(ALERT_ID, CANDIDATE_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.update(CANDIDATE_ID, ALERT_ID,
				new UpdateJobAlertRequest("Mới", null, null, null)))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("JOB_ALERT_NOT_FOUND");
				});
	}

	@Test
	void renamingKeepsLastCheckedAt() {
		JobAlert alert = existingAlert(true);
		when(alertRepository.findByIdAndCandidateId(ALERT_ID, CANDIDATE_ID)).thenReturn(Optional.of(alert));

		JobAlertResponse response = service.update(CANDIDATE_ID, ALERT_ID,
				new UpdateJobAlertRequest("Đổi tên", null, null, null));

		assertThat(response.name()).isEqualTo("Đổi tên");
		assertThat(response.lastCheckedAt()).isEqualTo(OLD);
	}

	@Test
	void changingFiltersRestartsTheCheck() {
		JobAlert alert = existingAlert(true);
		when(alertRepository.findByIdAndCandidateId(ALERT_ID, CANDIDATE_ID)).thenReturn(Optional.of(alert));
		JobAlertFilters kotlin = new JobAlertFilters("kotlin", null, null, null, null, null, null, null, null);

		JobAlertResponse response = service.update(CANDIDATE_ID, ALERT_ID,
				new UpdateJobAlertRequest(null, kotlin, null, null));

		assertThat(response.filters().keyword()).isEqualTo("kotlin");
		assertThat(response.lastCheckedAt()).isEqualTo(NOW);
	}

	@Test
	void switchingBackOnRestartsTheCheck() {
		JobAlert alert = existingAlert(false);
		when(alertRepository.findByIdAndCandidateId(ALERT_ID, CANDIDATE_ID)).thenReturn(Optional.of(alert));

		JobAlertResponse response = service.update(CANDIDATE_ID, ALERT_ID,
				new UpdateJobAlertRequest(null, null, null, true));

		assertThat(response.enabled()).isTrue();
		assertThat(response.lastCheckedAt()).isEqualTo(NOW);
	}

	@Test
	void deleteRemovesTheCandidatesOwnAlert() {
		JobAlert alert = existingAlert(true);
		when(alertRepository.findByIdAndCandidateId(ALERT_ID, CANDIDATE_ID)).thenReturn(Optional.of(alert));

		service.delete(CANDIDATE_ID, ALERT_ID);

		verify(alertRepository).delete(alert);
	}

	private static JobAlert existingAlert(boolean enabled) {
		JobAlert alert = new JobAlert(CANDIDATE_ID, "Java", JAVA, JobAlertFrequency.DAILY, OLD);
		alert.setEnabled(enabled);
		return alert;
	}
}
