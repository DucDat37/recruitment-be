package com.example.recruitment.dto.application;

import com.example.recruitment.dto.recommendation.RecommendationReason;

import java.math.BigDecimal;

/**
 * A candidate who has not applied but matches the job and allows recruiters to find them (UC-36, decisions P8-1 and
 * P8-12). Only the profile name and headline are shown: no contact details and no file. {@code resumeId} is the
 * candidate's resume with the best score.
 */
public record JobCandidateMatchResponse(
		Long candidateId,
		String fullName,
		String headline,
		Long resumeId,
		BigDecimal score,
		RecommendationReason reason,
		String summary
) {
}
