package com.example.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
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
 * A resume scored against a job by recruitment-ai (UC-29, phase 7). Read only here. {@code explanation} lists the
 * matched and missing skills, and is the source of the reasons shown in a recommendation (contract section 8B).
 */
@Entity
@Immutable
@Table(name = "match_results")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MatchResult {

	@Id
	private Long id;

	@Column(name = "resume_id", nullable = false)
	private Long resumeId;

	@Column(name = "job_id", nullable = false)
	private Long jobId;

	@Column(name = "model_version_id", nullable = false)
	private Long modelVersionId;

	@Column(name = "score", nullable = false)
	private BigDecimal score;

	@Column(name = "semantic_score")
	private BigDecimal semanticScore;

	@Column(name = "skill_score")
	private BigDecimal skillScore;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "explanation")
	private Map<String, Object> explanation;

	@Column(name = "computed_at", nullable = false)
	private LocalDateTime computedAt;

	/** Rows are written by recruitment-ai; this constructor is for tests. */
	public MatchResult(Long resumeId, Long jobId, Long modelVersionId, BigDecimal score, BigDecimal semanticScore,
					   BigDecimal skillScore, Map<String, Object> explanation, LocalDateTime computedAt) {
		this.resumeId = resumeId;
		this.jobId = jobId;
		this.modelVersionId = modelVersionId;
		this.score = score;
		this.semanticScore = semanticScore;
		this.skillScore = skillScore;
		this.explanation = explanation;
		this.computedAt = computedAt;
	}
}
