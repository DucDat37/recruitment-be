package com.example.recruitment.repository;

import com.example.recruitment.entity.Skill;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SkillRepository extends JpaRepository<Skill, Long> {

	boolean existsByNormalizedName(String normalizedName);

	boolean existsByNormalizedNameAndIdNot(String normalizedName, Long id);

	/**
	 * Finds skills whose name or one of whose aliases contains the search text. Skills whose name starts
	 * with the text come first, then the rest are sorted by name.
	 *
	 * @param contains LIKE pattern "%text%" with "!" as the escape character
	 * @param prefix   LIKE pattern "text%" with "!" as the escape character
	 */
	@Query("""
			SELECT s FROM Skill s
			WHERE s.normalizedName LIKE :contains ESCAPE '!'
			   OR s.id IN (SELECT a.skillId FROM SkillAlias a WHERE a.alias LIKE :contains ESCAPE '!')
			ORDER BY CASE WHEN s.normalizedName LIKE :prefix ESCAPE '!' THEN 0 ELSE 1 END, s.name
			""")
	List<Skill> search(@Param("contains") String contains, @Param("prefix") String prefix, Pageable pageable);

	/** Native queries because the JobPosting and Resume entities do not exist yet (UC-23, UC-19). */
	@Query(value = "SELECT COUNT(*) FROM job_skills WHERE skill_id = :skillId", nativeQuery = true)
	long countJobUsages(@Param("skillId") Long skillId);

	@Query(value = "SELECT COUNT(*) FROM resume_skills WHERE skill_id = :skillId", nativeQuery = true)
	long countResumeUsages(@Param("skillId") Long skillId);
}
