package com.example.recruitment.dto.job;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.WorkplaceType;

import java.time.LocalDateTime;

/** One row of a recruiter's job list (UC-23). {@code status} is the status users see. */
public record RecruiterJobSummaryResponse(
		Long id,
		String slug,
		String title,
		JobStatus status,
		EmploymentType employmentType,
		WorkplaceType workplaceType,
		String location,
		int skillCount,
		JobCreatorResponse createdBy,
		LocalDateTime publishedAt,
		LocalDateTime expiresAt,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
) {
}
