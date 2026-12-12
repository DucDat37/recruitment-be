package com.example.recruitment.dto.job;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.ExperienceLevel;
import com.example.recruitment.entity.enums.WorkplaceType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** One published job in the public search (UC-27). */
public record PublicJobSummaryResponse(
		Long id,
		String slug,
		String title,
		EmploymentType employmentType,
		WorkplaceType workplaceType,
		ExperienceLevel experienceLevel,
		int minExperienceMonths,
		BigDecimal salaryMin,
		BigDecimal salaryMax,
		String salaryCurrency,
		String location,
		LocalDateTime publishedAt,
		LocalDateTime expiresAt,
		JobCategoryRef category,
		List<PublicJobSkillResponse> skills,
		PublicCompanyResponse company
) {
}
