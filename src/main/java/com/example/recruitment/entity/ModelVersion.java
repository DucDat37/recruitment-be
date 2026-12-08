package com.example.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * A row of {@code model_versions}, read only. recruitment-ai registers its own models at start-up (for example
 * {@code qwen3:8b} / {@code prompt-v1} for extraction); managing them is UC-48. Only the columns needed to show
 * which model produced a result are mapped.
 */
@Entity
@Immutable
@Table(name = "model_versions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ModelVersion {

	@Id
	private Long id;

	@Column(name = "model_name", nullable = false, length = 120)
	private String modelName;

	@Column(nullable = false, length = 60)
	private String version;

	/** Rows are written by recruitment-ai; this constructor is for tests. */
	public ModelVersion(Long id, String modelName, String version) {
		this.id = id;
		this.modelName = modelName;
		this.version = version;
	}
}
