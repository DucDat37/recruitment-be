package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.ModelTask;
import com.example.recruitment.entity.enums.ModelVersionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * A row of {@code model_versions}. recruitment-ai also registers its own rows at start-up, so the Java side must
 * not assume it is the only writer. Admins register and activate versions through UC-48.
 */
@Entity
@Table(name = "model_versions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ModelVersion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "model_name", nullable = false, length = 120)
	private String modelName;

	@Column(nullable = false, length = 60)
	private String version;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(nullable = false, updatable = false)
	private ModelTask task;

	@Column(name = "artifact_uri", length = 700)
	private String artifactUri;

	@Column(name = "embedding_dimensions")
	private Integer embeddingDimensions;

	@JdbcTypeCode(SqlTypes.JSON)
	private Map<String, Object> metrics;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(nullable = false)
	private ModelVersionStatus status;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	/** Used by tests that need a version without the other columns. */
	public ModelVersion(Long id, String modelName, String version) {
		this.id = id;
		this.modelName = modelName;
		this.version = version;
	}

	/** A newly registered version, which starts as DRAFT (UC-48). */
	public ModelVersion(String modelName, String version, ModelTask task, String artifactUri,
						Integer embeddingDimensions, Map<String, Object> metrics) {
		this.modelName = modelName;
		this.version = version;
		this.task = task;
		this.artifactUri = artifactUri;
		this.embeddingDimensions = embeddingDimensions;
		this.metrics = metrics;
		this.status = ModelVersionStatus.DRAFT;
	}

	public void changeStatus(ModelVersionStatus newStatus) {
		this.status = newStatus;
	}
}
