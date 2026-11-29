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
import lombok.Setter;

/** A skill in the shared dictionary used by job postings, CVs and the AI extraction track (UC-08). */
@Entity
@Table(name = "skills")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Skill {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 120)
	private String name;

	/** Lookup key produced by SkillNormalizer. Unique across all skills. */
	@Column(name = "normalized_name", nullable = false, unique = true, length = 120)
	private String normalizedName;

	/** Free-text grouping label, not linked to job categories. */
	@Column(length = 80)
	private String category;

	public Skill(String name, String normalizedName, String category) {
		this.name = name;
		this.normalizedName = normalizedName;
		this.category = category;
	}
}
