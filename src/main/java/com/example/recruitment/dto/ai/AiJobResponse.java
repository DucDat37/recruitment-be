package com.example.recruitment.dto.ai;

import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;

import java.time.LocalDateTime;

/** A task in the AI queue as seen by administrators (UC-49). */
public record AiJobResponse(
		String id,
		AiTaskType taskType,
		AiJobStatus status,
		Long resumeId,
		Long jobId,
		int attempts,
		int maxAttempts,
		String errorMessage,
		LocalDateTime createdAt,
		LocalDateTime startedAt,
		LocalDateTime completedAt
) {

	public static AiJobResponse from(AiProcessingJob job) {
		return new AiJobResponse(job.getId(), job.getTaskType(), job.getStatus(), job.getResumeId(), job.getJobId(),
				job.getAttempts(), job.getMaxAttempts(), job.getErrorMessage(), job.getCreatedAt(),
				job.getStartedAt(), job.getCompletedAt());
	}
}
