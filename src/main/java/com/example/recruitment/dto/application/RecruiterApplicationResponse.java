package com.example.recruitment.dto.application;

import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.entity.enums.MatchStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One application to the recruiter's job (UC-36, UC-37). {@code score} is set only when {@code matchStatus} is
 * READY; the details are in {@code GET /api/recruiter/applications/{id}/match}.
 */
public record RecruiterApplicationResponse(
		Long id,
		Long jobId,
		ApplicationStatus status,
		String coverLetter,
		LocalDateTime appliedAt,
		LocalDateTime updatedAt,
		ApplicantResponse candidate,
		ApplicationResumeRef resume,
		MatchStatus matchStatus,
		BigDecimal score
) {
}
