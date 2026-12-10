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
 * A company a candidate follows (UC-39). Implements {@link Persistable} because the key is assigned, not generated.
 */
@Entity
@Table(name = "company_followers")
@IdClass(CompanyFollowerId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CompanyFollower implements Persistable<CompanyFollowerId> {

	@Id
	@Column(name = "candidate_id")
	private Long candidateId;

	@Id
	@Column(name = "company_id")
	private Long companyId;

	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@Transient
	@Getter(AccessLevel.NONE)
	private boolean newEntity = true;

	public CompanyFollower(Long candidateId, Long companyId, LocalDateTime createdAt) {
		this.candidateId = candidateId;
		this.companyId = companyId;
		this.createdAt = createdAt;
	}

	@Override
	public CompanyFollowerId getId() {
		return new CompanyFollowerId(candidateId, companyId);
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
