package com.example.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * An alternative spelling of a skill, e.g. "js" for JavaScript. The skill is kept as a plain id, the same
 * way {@link JobCategory} keeps its parent, because aliases are always loaded through the skill id.
 */
@Entity
@Table(name = "skill_aliases")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkillAlias {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "skill_id", nullable = false)
	private Long skillId;

	/** Normalized alias text. Unique across all skills, so one text always points to one skill. */
	@Column(nullable = false, unique = true, length = 150)
	private String alias;

	public SkillAlias(Long skillId, String alias) {
		this.skillId = skillId;
		this.alias = alias;
	}
}
