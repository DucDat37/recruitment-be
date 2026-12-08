package com.example.recruitment.dto.job;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.ExperienceLevel;
import com.example.recruitment.entity.enums.WorkplaceType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** A published job as anyone sees it (UC-28). */
public record PublicJobDetailResponse(
		Long id,
		String slug,
		String title,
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
		LocalDateTime publishedAt,
		LocalDateTime expiresAt,
		JobCategoryRef category,
		List<PublicJobSkillResponse> skills,
		PublicCompanyResponse company
) {
}
