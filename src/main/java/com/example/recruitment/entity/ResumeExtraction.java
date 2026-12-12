package com.example.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * The result of parsing a resume with one model (UC-20), written by recruitment-ai and read only here.
 *
 * <p>{@code extracted_data} is the JSON document described in {@code docs/ai-service-contract.md}
 * ({@code schemaVersion} 1); it is returned to the candidate as it is. {@code extracted_text} is not mapped: it is
 * long and never returned.</p>
 */
@Entity
@Immutable
@Table(name = "resume_extractions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ResumeExtraction {

	@Id
	private Long id;

	@Column(name = "resume_id", nullable = false)
	private Long resumeId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "model_version_id", nullable = false)
	private ModelVersion modelVersion;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "extracted_data")
	private Map<String, Object> extractedData;

	@Column(precision = 5, scale = 4)
	private BigDecimal confidence;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	/** Rows are written by recruitment-ai; this constructor is for tests. */
	public ResumeExtraction(Long resumeId, ModelVersion modelVersion, Map<String, Object> extractedData,
							BigDecimal confidence, LocalDateTime createdAt) {
		this.resumeId = resumeId;
		this.modelVersion = modelVersion;
		this.extractedData = extractedData;
		this.confidence = confidence;
		this.createdAt = createdAt;
	}
}
