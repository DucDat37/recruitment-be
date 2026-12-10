package com.example.recruitment.dto.application;

import com.example.recruitment.entity.enums.ApplicationStatus;

import java.time.LocalDateTime;

/** One of the candidate's own applications (UC-34, UC-35). */
public record CandidateApplicationResponse(
		Long id,
		ApplicationStatus status,
		String coverLetter,
		LocalDateTime appliedAt,
		LocalDateTime updatedAt,
		ApplicationJobRef job,
		ApplicationResumeRef resume
) {
}
