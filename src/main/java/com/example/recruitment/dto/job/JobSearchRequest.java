package com.example.recruitment.dto.job;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.ExperienceLevel;
import com.example.recruitment.entity.enums.WorkplaceType;

import java.math.BigDecimal;
import java.util.List;

/** Query parameters of the public job search (UC-27), as received; the service checks them. */
public record JobSearchRequest(
		String keyword,
		List<Long> skillIds,
		String location,
		EmploymentType employmentType,
		WorkplaceType workplaceType,
		ExperienceLevel experienceLevel,
		BigDecimal salaryMin,
		String salaryCurrency,
		Long categoryId,
		int page,
		int size
) {
}
