package com.example.recruitment.dto.recommendation;

import java.math.BigDecimal;
import java.util.List;

/**
 * Why a job was recommended (contract section 9A). Stored as JSON in {@code recommendation_items.reason}.
 *
 * @param skillScore            share of the job's skills the resume has, weighted (0 to 1)
 * @param semanticScore         normalized similarity of the resume and the job text (0 to 1)
 * @param matchedSkills         names of the skills both have, at most five
 * @param missingRequiredSkills names of required skills the resume lacks
 * @param matchedCount          number of skills both have
 * @param jobSkillCount         number of skills the job asks for
 */
public record RecommendationReason(
		BigDecimal skillScore,
		BigDecimal semanticScore,
		List<String> matchedSkills,
		List<String> missingRequiredSkills,
		int matchedCount,
		int jobSkillCount
) {
}
