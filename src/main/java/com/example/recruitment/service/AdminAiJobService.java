package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.ai.AiJobBulkRetryResponse;
import com.example.recruitment.dto.ai.AiJobResponse;
import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.AiProcessingJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Administration of the AI queue (UC-49): list the tasks and retry failed ones.
 *
 * <p>A retry puts a FAILED task back in the queue and raises {@code max_attempts} by one, so the worker can claim
 * it again. {@code attempts} is kept as history, because the worker increments it when it claims a task.</p>
 */
@Service
@RequiredArgsConstructor
public class AdminAiJobService {

	/** Upper bound for the page size of the admin list. */
	static final int MAX_PAGE_SIZE = 100;
	/** Upper bound for the tasks requeued by one bulk retry. */
	static final int MAX_BULK_RETRY = 200;

	private final AiProcessingJobRepository aiProcessingJobRepository;
	private final AuditLogService auditLogService;

	/** Newest first. A null status lists every task. */
	@Transactional(readOnly = true)
	public PageResponse<AiJobResponse> search(AiJobStatus status, int page, int size) {
		Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
				Sort.by(Sort.Direction.DESC, "createdAt", "id"));
		Page<AiProcessingJob> result = aiProcessingJobRepository.search(status, pageable);
		return PageResponse.of(result.getContent().stream().map(AiJobResponse::from).toList(), result);
	}

	@Transactional
	public AiJobResponse retry(Long adminId, String jobId) {
		AiProcessingJob job = aiProcessingJobRepository.findById(jobId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "AI_JOB_NOT_FOUND",
						"Không tìm thấy tác vụ AI"));
		if (job.getStatus() != AiJobStatus.FAILED) {
			throw retryNotAllowed("Chỉ có thể chạy lại tác vụ đã lỗi");
		}

		int attempts = job.getAttempts();
		int maxAttemptsBefore = job.getMaxAttempts();
		// Conditional update: returns 0 when another request changed the task after it was read above.
		if (aiProcessingJobRepository.requeueIfFailed(jobId) == 0) {
			throw retryNotAllowed("Tác vụ vừa thay đổi trạng thái, vui lòng tải lại");
		}

		recordRetry(adminId, jobId, attempts, maxAttemptsBefore);
		// The bulk update cleared the persistence context, so reload the task for the response.
		AiProcessingJob retried = aiProcessingJobRepository.findById(jobId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "AI_JOB_NOT_FOUND",
						"Không tìm thấy tác vụ AI"));
		return AiJobResponse.from(retried);
	}

	/**
	 * Retries the FAILED tasks, oldest first, at most {@value #MAX_BULK_RETRY} per call. A task that changed status
	 * in the meantime is skipped.
	 */
	@Transactional
	public AiJobBulkRetryResponse retryAllFailed(Long adminId) {
		Page<AiProcessingJob> failed = aiProcessingJobRepository.search(AiJobStatus.FAILED,
				PageRequest.of(0, MAX_BULK_RETRY, Sort.by(Sort.Direction.ASC, "createdAt", "id")));
		// Requeue everything before writing audit entries: each bulk update clears the persistence context.
		List<AiProcessingJob> retried = failed.getContent().stream()
				.filter(job -> aiProcessingJobRepository.requeueIfFailed(job.getId()) == 1)
				.toList();
		retried.forEach(job -> recordRetry(adminId, job.getId(), job.getAttempts(), job.getMaxAttempts()));
		return new AiJobBulkRetryResponse(retried.size(),
				failed.getTotalElements() - failed.getNumberOfElements());
	}

	private void recordRetry(Long adminId, String jobId, int attempts, int maxAttemptsBefore) {
		auditLogService.record(adminId, "AI_JOB_RETRIED", "AI_JOB", jobId,
				Map.of("attempts", attempts,
						"maxAttemptsFrom", maxAttemptsBefore,
						"maxAttemptsTo", maxAttemptsBefore + 1));
	}

	private static ApiException retryNotAllowed(String message) {
		return new ApiException(HttpStatus.CONFLICT, "AI_JOB_RETRY_NOT_ALLOWED", message);
	}
}
