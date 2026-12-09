package com.example.recruitment.entity;

import com.example.recruitment.dto.recommendation.RecommendationReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

import java.math.BigDecimal;

/**
 * A job in a recommendation batch, with its place in the list and the reason it was recommended (UC-30). Written by
 * recruitment-be. The key is assigned, so the entity implements {@link Persistable}, as {@link ResumeSkill} does.
 */
@Entity
@Table(name = "recommendation_items")
@IdClass(RecommendationItemId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecommendationItem implements Persistable<RecommendationItemId> {

	@Id
	@Column(name = "batch_id", length = 36)
	private String batchId;

	@Id
	@Column(name = "job_id")
	private Long jobId;

	@Column(name = "rank_no", nullable = false, updatable = false)
	private int rankNo;

	@Column(name = "score", nullable = false, updatable = false)
	private BigDecimal score;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "reason", updatable = false)
	private RecommendationReason reason;

	@Transient
	@Getter(AccessLevel.NONE)
	private boolean newEntity = true;

	private RecommendationItem(String batchId, Long jobId, int rankNo, BigDecimal score,
							   RecommendationReason reason) {
		this.batchId = batchId;
		this.jobId = jobId;
		this.rankNo = rankNo;
		this.score = score;
		this.reason = reason;
	}

	/** A new item of a batch. {@code rankNo} starts at 1. */
	public static RecommendationItem create(String batchId, Long jobId, int rankNo, BigDecimal score,
											RecommendationReason reason) {
		return new RecommendationItem(batchId, jobId, rankNo, score, reason);
	}

	@Override
	public RecommendationItemId getId() {
		return new RecommendationItemId(batchId, jobId);
	}

	@Override
	public boolean isNew() {
		return newEntity;
	}

	@PostLoad
	@PostPersist
	void markNotNew() {
		this.newEntity = false;
	}
}
