package com.example.recruitment.dto.application;

import com.example.recruitment.dto.recommendation.RecommendationReason;
import com.example.recruitment.entity.enums.MatchStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * How well the submitted resume matches the job (UC-29, decision P8-10). {@code score}, {@code reason},
 * {@code summary} and {@code computedAt} are null unless {@code status} is READY.
 */
public record ApplicationMatchResponse(
		Long applicationId,
		Long jobId,
		Long resumeId,
		MatchStatus status,
		BigDecimal score,
		RecommendationReason reason,
		String summary,
		LocalDateTime computedAt
) {
}
