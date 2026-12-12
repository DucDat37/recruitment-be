package com.example.recruitment.dto.model;

import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.enums.ModelTask;
import com.example.recruitment.entity.enums.ModelVersionStatus;

import java.time.LocalDateTime;
import java.util.Map;

/** A model version as seen by administrators. */
public record ModelVersionResponse(
		Long id,
		String modelName,
		String version,
		ModelTask task,
		String artifactUri,
		Integer embeddingDimensions,
		Map<String, Object> metrics,
		ModelVersionStatus status,
		LocalDateTime createdAt
) {

	public static ModelVersionResponse from(ModelVersion model) {
		return new ModelVersionResponse(model.getId(), model.getModelName(), model.getVersion(), model.getTask(),
				model.getArtifactUri(), model.getEmbeddingDimensions(), model.getMetrics(), model.getStatus(),
				model.getCreatedAt());
	}
}
