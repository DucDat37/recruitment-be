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

import java.math.BigDecimal;

/**
 * A skill a job posting asks for (UC-24): required or nice to have, with a weight used by matching (phase 7).
 *
 * <p>Implements {@link Persistable} because the key is assigned, not generated.</p>
 */
@Entity
@Table(name = "job_skills")
@IdClass(JobSkillId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JobSkill implements Persistable<JobSkillId> {

	@Id
	@Column(name = "job_id")
	private Long jobId;

	@Id
	@Column(name = "skill_id")
	private Long skillId;

	@Column(name = "is_required", nullable = false)
	private boolean required;

	@Column(nullable = false, precision = 5, scale = 2)
	private BigDecimal weight;

	@Transient
	@Getter(AccessLevel.NONE)
	private boolean newEntity = true;

	public JobSkill(Long jobId, Long skillId, boolean required, BigDecimal weight) {
		this.jobId = jobId;
		this.skillId = skillId;
		this.required = required;
		this.weight = weight;
	}

	@Override
	public JobSkillId getId() {
		return new JobSkillId(jobId, skillId);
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
