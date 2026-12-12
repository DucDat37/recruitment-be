package com.example.recruitment.repository;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.ExperienceLevel;
import com.example.recruitment.entity.enums.WorkplaceType;

import java.math.BigDecimal;
import java.util.List;

/**
 * Filters of the public job search (UC-27), already checked and normalized by the service. Null or empty means
 * "no filter".
 *
 * @param keywordPatterns LIKE patterns ("%word%", escaped with "!") that {@code jobs.search_text} must all match
 * @param locationPattern LIKE pattern (escaped with "!") for {@code jobs.location_search}
 * @param salaryMin       lowest acceptable salary; jobs without salary are left out when it is set
 * @param salaryCurrency  currency {@code salaryMin} is in; only used with {@code salaryMin}
 * @param categoryIds     the requested category and its children
 * @param skillIds        a job matches when it asks for at least one of them
 */
public record JobSearchFilter(
		List<String> keywordPatterns,
		String locationPattern,
		EmploymentType employmentType,
		WorkplaceType workplaceType,
		ExperienceLevel experienceLevel,
		BigDecimal salaryMin,
		String salaryCurrency,
		List<Long> categoryIds,
		List<Long> skillIds
) {
}
