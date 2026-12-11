package com.example.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One row of {@code evaluation_results} (UC-50, phase 11): Precision@K, Recall@K and NDCG@K of one matching model
 * version for one K. Written by recruitment-ai once a day; read only here.
 */
@Entity
@Immutable
@Table(name = "evaluation_results")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EvaluationResult {

	@Id
	private Long id;

	@Column(name = "model_version_id", nullable = false)
	private Long modelVersionId;

	@Column(nullable = false)
	private Integer k;

	@Column(name = "precision_at_k", nullable = false)
	private BigDecimal precisionAtK;

	@Column(name = "recall_at_k", nullable = false)
	private BigDecimal recallAtK;

	@Column(name = "ndcg_at_k", nullable = false)
	private BigDecimal ndcgAtK;

	@Column(name = "sample_size", nullable = false)
	private Integer sampleSize;

	@Column(name = "excluded_candidates", nullable = false)
	private Integer excludedCandidates;

	@Column(name = "computed_at", nullable = false)
	private LocalDateTime computedAt;

	/** Rows are written by recruitment-ai; this constructor is for tests. */
	public EvaluationResult(Long id, Long modelVersionId, Integer k, BigDecimal precisionAtK, BigDecimal recallAtK,
							BigDecimal ndcgAtK, Integer sampleSize, Integer excludedCandidates,
							LocalDateTime computedAt) {
		this.id = id;
		this.modelVersionId = modelVersionId;
		this.k = k;
		this.precisionAtK = precisionAtK;
		this.recallAtK = recallAtK;
		this.ndcgAtK = ndcgAtK;
		this.sampleSize = sampleSize;
		this.excludedCandidates = excludedCandidates;
		this.computedAt = computedAt;
	}
}
