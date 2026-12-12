package com.example.recruitment.dto.interaction;

import com.example.recruitment.dto.job.PublicJobSummaryResponse;

import java.time.LocalDateTime;

/**
 * A saved job (UC-39). {@code available} is false once the job is no longer public (decision P9-2); the card is
 * still shown so the candidate can remove it.
 */
public record SavedJobResponse(
		LocalDateTime savedAt,
		boolean available,
		PublicJobSummaryResponse job
) {
}
