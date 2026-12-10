package com.example.recruitment.service;

import com.example.recruitment.dto.interaction.SavedJobResponse;
import com.example.recruitment.dto.job.PublicJobSummaryResponse;
import com.example.recruitment.entity.CandidateJobEvent;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.SavedJob;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobEventType;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CandidateJobEventRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.SavedJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavedJobServiceTest {

	private static final Long CANDIDATE_ID = 8L;
	private static final Long JOB_ID = 1L;
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);

	@Mock
	private SavedJobRepository savedJobRepository;

	@Mock
	private JobRepository jobRepository;

	@Mock
	private CandidateJobEventRepository eventRepository;

	@Mock
	private PublicJobService publicJobService;

	@Mock
	private Job job;

	private SavedJobService service;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(NOW.atZone(RecruiterJobService.ZONE).toInstant(), RecruiterJobService.ZONE);
		service = new SavedJobService(savedJobRepository, jobRepository, eventRepository, publicJobService, clock);
	}

	@Test
	void save_storesSavedJobAndWritesSaveEvent() {
		PublicJobSummaryResponse summary = mock(PublicJobSummaryResponse.class);
		when(jobRepository.findVisible(eq(JOB_ID), eq(JobStatus.PUBLISHED), eq(NOW), eq(CompanyStatus.VERIFIED)))
				.thenReturn(Optional.of(job));
		when(savedJobRepository.existsByCandidateIdAndJobId(CANDIDATE_ID, JOB_ID)).thenReturn(false);
		when(publicJobService.toSummaries(List.of(job))).thenReturn(List.of(summary));

		SavedJobResponse response = service.save(CANDIDATE_ID, JOB_ID);

		assertThat(response.available()).isTrue();
		assertThat(response.savedAt()).isEqualTo(NOW);
		verify(savedJobRepository).saveAndFlush(any(SavedJob.class));
		ArgumentCaptor<CandidateJobEvent> event = ArgumentCaptor.forClass(CandidateJobEvent.class);
		verify(eventRepository).save(event.capture());
		assertThat(event.getValue().getEventType()).isEqualTo(JobEventType.SAVE);
		assertThat(event.getValue().getMetadata()).isNull();
	}

	@Test
	void save_rejectsJobThatIsNotPublic() {
		when(jobRepository.findVisible(eq(JOB_ID), eq(JobStatus.PUBLISHED), eq(NOW), eq(CompanyStatus.VERIFIED)))
				.thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.save(CANDIDATE_ID, JOB_ID))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("JOB_NOT_FOUND");
				});
		verify(savedJobRepository, never()).saveAndFlush(any());
		verify(eventRepository, never()).save(any());
	}

	@Test
	void save_rejectsJobAlreadySaved() {
		when(jobRepository.findVisible(eq(JOB_ID), eq(JobStatus.PUBLISHED), eq(NOW), eq(CompanyStatus.VERIFIED)))
				.thenReturn(Optional.of(job));
		when(savedJobRepository.existsByCandidateIdAndJobId(CANDIDATE_ID, JOB_ID)).thenReturn(true);

		assertThatThrownBy(() -> service.save(CANDIDATE_ID, JOB_ID))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(ex.getCode()).isEqualTo("JOB_ALREADY_SAVED");
				});
		verify(savedJobRepository, never()).saveAndFlush(any());
		verify(eventRepository, never()).save(any());
	}

	@Test
	void unsave_answersNotFoundWhenJobWasNotSaved() {
		when(savedJobRepository.deleteByCandidateIdAndJobId(CANDIDATE_ID, JOB_ID)).thenReturn(0L);

		assertThatThrownBy(() -> service.unsave(CANDIDATE_ID, JOB_ID))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("SAVED_JOB_NOT_FOUND");
				});
	}

	@Test
	void unsave_removesSavedJob() {
		when(savedJobRepository.deleteByCandidateIdAndJobId(CANDIDATE_ID, JOB_ID)).thenReturn(1L);

		service.unsave(CANDIDATE_ID, JOB_ID);

		verify(savedJobRepository).deleteByCandidateIdAndJobId(CANDIDATE_ID, JOB_ID);
	}
}
