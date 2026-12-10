package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.ExperienceLevel;
import com.example.recruitment.entity.enums.WorkplaceType;

import java.math.BigDecimal;
import java.util.List;

/**
 * The filters of a job alert: the same fields as the public job search (UC-27). Stored as JSON in
 * {@code job_alerts.filters}.
 */
public record JobAlertFilters(
		String keyword,
		List<Long> skillIds,
		String location,
		EmploymentType employmentType,
		WorkplaceType workplaceType,
		ExperienceLevel experienceLevel,
		BigDecimal salaryMin,
		String salaryCurrency,
		Long categoryId
) {

	/** True when at least one filter narrows the search. {@code salaryCurrency} alone does not count (P9-11). */
	public boolean hasCondition() {
		return (keyword != null && !keyword.isBlank())
				|| (skillIds != null && !skillIds.isEmpty())
				|| (location != null && !location.isBlank())
				|| employmentType != null
				|| workplaceType != null
				|| experienceLevel != null
				|| salaryMin != null
				|| categoryId != null;
	}
}
