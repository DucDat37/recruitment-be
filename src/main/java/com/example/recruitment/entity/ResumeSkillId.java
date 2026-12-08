package com.example.recruitment.entity;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** Primary key of {@link ResumeSkill}: {@code (resume_id, skill_id)}. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ResumeSkillId implements Serializable {

	private Long resumeId;
	private Long skillId;
}
