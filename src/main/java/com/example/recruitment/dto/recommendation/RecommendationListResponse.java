package com.example.recruitment.dto.recommendation;

import com.example.recruitment.entity.enums.RecommendationStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The candidate's recommendations (UC-31). With {@code PENDING}, {@code batchId} and {@code generatedAt} are null and
 * {@code items} is empty.
 */
public record RecommendationListResponse(
		String batchId,
		LocalDateTime generatedAt,
		RecommendationStatus status,
		RecommendationResumeResponse resume,
		List<RecommendationItemResponse> items
) {
}
