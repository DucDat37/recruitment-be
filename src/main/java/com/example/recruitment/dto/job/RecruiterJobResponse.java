package com.example.recruitment.dto.job;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.ExperienceLevel;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.WorkplaceType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * A job posting as its company's recruiters see it (UC-23 to UC-25).
 *
 * @param status the status users see: a PUBLISHED job past {@code expiresAt} is EXPIRED
 */
public record RecruiterJobResponse(
		Long id,
		String slug,
		String title,
		JobStatus status,
		String description,
		String requirements,
		String benefits,
		EmploymentType employmentType,
		WorkplaceType workplaceType,
		ExperienceLevel experienceLevel,
		int minExperienceMonths,
		BigDecimal salaryMin,
		BigDecimal salaryMax,
		String salaryCurrency,
		String location,
		int openings,
		JobCategoryRef category,
		List<JobSkillResponse> skills,
		JobCreatorResponse createdBy,
		LocalDateTime publishedAt,
		LocalDateTime expiresAt,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
) {
}
