package com.example.recruitment.service;

import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.PageImpl;
import com.example.recruitment.dto.ai.AiJobBulkRetryResponse;
import com.example.recruitment.dto.ai.AiJobResponse;
import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.AiProcessingJobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAiJobServiceTest {

	private static final Long ADMIN_ID = 1L;

	@Mock
	private AiProcessingJobRepository aiProcessingJobRepository;

	@Mock
	private AuditLogService auditLogService;

	@InjectMocks
	private AdminAiJobService adminAiJobService;

	/** A job as the worker leaves it after the last attempt failed. */
	private static AiProcessingJob failedJob() {
		AiProcessingJob job = AiProcessingJob.queued(7L, AiTaskType.PARSE_RESUME);
		ReflectionTestUtils.setField(job, "status", AiJobStatus.FAILED);
		ReflectionTestUtils.setField(job, "attempts", 3);
		ReflectionTestUtils.setField(job, "maxAttempts", 3);
		return job;
	}

	@Test
	void retryOfUnknownJobGives404() {
		assertThatThrownBy(() -> adminAiJobService.retry(ADMIN_ID, "missing"))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("AI_JOB_NOT_FOUND");
				});
	}

	@Test
	void retryOfAJobThatIsNotFailedGives409() {
		AiProcessingJob queued = AiProcessingJob.queued(7L, AiTaskType.PARSE_RESUME);
		when(aiProcessingJobRepository.findById(queued.getId())).thenReturn(Optional.of(queued));

		assertThatThrownBy(() -> adminAiJobService.retry(ADMIN_ID, queued.getId()))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(ex.getCode()).isEqualTo("AI_JOB_RETRY_NOT_ALLOWED");
				});
	}

	@Test
	void retryLosingARaceGives409() {
		AiProcessingJob job = failedJob();
		when(aiProcessingJobRepository.findById(job.getId())).thenReturn(Optional.of(job));
		when(aiProcessingJobRepository.requeueIfFailed(job.getId())).thenReturn(0);

		assertThatThrownBy(() -> adminAiJobService.retry(ADMIN_ID, job.getId()))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("AI_JOB_RETRY_NOT_ALLOWED"));
	}

	@Test
	void retryRequeuesTheJobKeepsAttemptsAndWritesAnAuditEntry() {
		AiProcessingJob job = failedJob();
		AiProcessingJob reloaded = AiProcessingJob.queued(7L, AiTaskType.PARSE_RESUME);
		ReflectionTestUtils.setField(reloaded, "id", job.getId());
		ReflectionTestUtils.setField(reloaded, "attempts", 3);
		ReflectionTestUtils.setField(reloaded, "maxAttempts", 4);
		when(aiProcessingJobRepository.findById(job.getId())).thenReturn(Optional.of(job), Optional.of(reloaded));
		when(aiProcessingJobRepository.requeueIfFailed(job.getId())).thenReturn(1);

		AiJobResponse response = adminAiJobService.retry(ADMIN_ID, job.getId());

		assertThat(response.status()).isEqualTo(AiJobStatus.QUEUED);
		assertThat(response.attempts()).isEqualTo(3);
		assertThat(response.maxAttempts()).isEqualTo(4);
		verify(auditLogService).record(eq(ADMIN_ID), eq("AI_JOB_RETRIED"), eq("AI_JOB"), eq(job.getId()), anyMap());
	}

	@Test
	void retryAllFailedRequeuesEachTaskSkipsChangedOnesAndReportsTheRest() {
		AiProcessingJob first = failedJob();
		AiProcessingJob changed = failedJob();
		when(aiProcessingJobRepository.search(eq(AiJobStatus.FAILED), any()))
				.thenReturn(new PageImpl<>(List.of(first, changed),
						PageRequest.of(0, 2), 5));
		when(aiProcessingJobRepository.requeueIfFailed(first.getId())).thenReturn(1);
		when(aiProcessingJobRepository.requeueIfFailed(changed.getId())).thenReturn(0);

		AiJobBulkRetryResponse response = adminAiJobService.retryAllFailed(ADMIN_ID);

		assertThat(response.retried()).isEqualTo(1);
		assertThat(response.remaining()).isEqualTo(3);
		verify(auditLogService).record(eq(ADMIN_ID), eq("AI_JOB_RETRIED"), eq("AI_JOB"), eq(first.getId()), any());
		verifyNoMoreInteractions(auditLogService);
	}
}
