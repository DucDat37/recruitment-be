package com.example.recruitment.dto.job;

import com.example.recruitment.entity.enums.JobStatusAction;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Publishes, pauses or closes a job posting (UC-25).
 *
 * @param expiresAt only read by PUBLISH: when the job stops being shown, at most 90 days ahead. Missing means
 *                  30 days, or the current date when republishing a paused job that has not expired yet.
 */
public record ChangeJobStatusRequest(
		@NotNull(message = "Thao tác không được để trống")
		JobStatusAction action,

		LocalDateTime expiresAt
) {
}
