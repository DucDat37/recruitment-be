package com.example.recruitment.entity;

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
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;

/**
 * A job a candidate saved for later (UC-39). Implements {@link Persistable} because the key is assigned, not
 * generated.
 */
@Entity
@Table(name = "saved_jobs")
@IdClass(SavedJobId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SavedJob implements Persistable<SavedJobId> {

	@Id
	@Column(name = "candidate_id")
	private Long candidateId;

	@Id
	@Column(name = "job_id")
	private Long jobId;

	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@Transient
	@Getter(AccessLevel.NONE)
	private boolean newEntity = true;

	public SavedJob(Long candidateId, Long jobId, LocalDateTime createdAt) {
		this.candidateId = candidateId;
		this.jobId = jobId;
		this.createdAt = createdAt;
	}

	@Override
	public SavedJobId getId() {
		return new SavedJobId(candidateId, jobId);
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
