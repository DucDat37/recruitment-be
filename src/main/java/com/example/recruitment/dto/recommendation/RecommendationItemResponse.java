package com.example.recruitment.dto.recommendation;

import com.example.recruitment.dto.job.PublicJobSummaryResponse;

import java.math.BigDecimal;

/**
 * One recommended job (UC-31). {@code job} is the same card as in the public job search; {@code summary} is a short
 * Vietnamese sentence built from {@code reason}.
 */
public record RecommendationItemResponse(
		int rank,
		BigDecimal score,
		PublicJobSummaryResponse job,
		RecommendationReason reason,
		String summary
) {
}
