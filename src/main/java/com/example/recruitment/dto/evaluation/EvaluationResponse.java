package com.example.recruitment.dto.evaluation;

import com.example.recruitment.entity.EvaluationResult;
import com.example.recruitment.entity.ModelVersion;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * The evaluation of one matching model version at one K (UC-51). {@code computedAt} is when recruitment-ai
 * computed the numbers, so the reader knows how old they are.
 */
public record EvaluationResponse(
		Long modelVersionId,
		String modelName,
		String version,
		Integer k,
		BigDecimal precisionAtK,
		BigDecimal recallAtK,
		BigDecimal ndcgAtK,
		Integer sampleSize,
		Integer excludedCandidates,
		LocalDateTime computedAt
) {

	public static EvaluationResponse of(ModelVersion modelVersion, EvaluationResult result) {
		return new EvaluationResponse(
				modelVersion.getId(),
				modelVersion.getModelName(),
				modelVersion.getVersion(),
				result.getK(),
				result.getPrecisionAtK(),
				result.getRecallAtK(),
				result.getNdcgAtK(),
				result.getSampleSize(),
				result.getExcludedCandidates(),
				result.getComputedAt()
		);
	}
}
