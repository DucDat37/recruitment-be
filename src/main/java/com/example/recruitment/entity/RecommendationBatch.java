package com.example.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * One list of recommended jobs for a candidate's resume (UC-30). Written by recruitment-be; old batches are kept as
 * history. The id is a UUID assigned here, so the entity implements {@link Persistable}.
 */
@Entity
@Table(name = "recommendation_batches")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecommendationBatch implements Persistable<String> {

	@Id
	@Column(length = 36)
	private String id;

	@Column(name = "candidate_id", nullable = false, updatable = false)
	private Long candidateId;

	@Column(name = "resume_id", nullable = false, updatable = false)
	private Long resumeId;

	@Column(name = "model_version_id", nullable = false, updatable = false)
	private Long modelVersionId;

	@Column(name = "generated_at", nullable = false, updatable = false)
	private LocalDateTime generatedAt;

	@Transient
	@Getter(AccessLevel.NONE)
	private boolean newEntity = true;

	private RecommendationBatch(String id, Long candidateId, Long resumeId, Long modelVersionId,
								LocalDateTime generatedAt) {
		this.id = id;
		this.candidateId = candidateId;
		this.resumeId = resumeId;
		this.modelVersionId = modelVersionId;
		this.generatedAt = generatedAt;
	}

	/** A new batch for one resume, with a random UUID id. {@code modelVersionId} is the MATCHING row in use. */
	public static RecommendationBatch create(Long candidateId, Long resumeId, Long modelVersionId,
											 LocalDateTime generatedAt) {
		return new RecommendationBatch(UUID.randomUUID().toString(), candidateId, resumeId, modelVersionId,
				generatedAt);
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
