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
 * A skill of a resume. recruitment-ai writes the whole list when it parses the resume (UC-20); the candidate edits
 * it afterwards (UC-22). {@code confidence} is null for skills the candidate added.
 *
 * <p>Implements {@link Persistable} because the key is assigned, not generated.</p>
 */
@Entity
@Table(name = "resume_skills")
@IdClass(ResumeSkillId.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ResumeSkill implements Persistable<ResumeSkillId> {

	@Id
	@Column(name = "resume_id")
	private Long resumeId;

	@Id
	@Column(name = "skill_id")
	private Long skillId;

	@Column(precision = 5, scale = 4)
	private BigDecimal confidence;

	@Transient
	@Getter(AccessLevel.NONE)
	private boolean newEntity = true;

	public ResumeSkill(Long resumeId, Long skillId, BigDecimal confidence) {
		this.resumeId = resumeId;
		this.skillId = skillId;
		this.confidence = confidence;
	}

	@Override
	public ResumeSkillId getId() {
		return new ResumeSkillId(resumeId, skillId);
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
