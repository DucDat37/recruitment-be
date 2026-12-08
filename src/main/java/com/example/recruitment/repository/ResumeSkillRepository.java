package com.example.recruitment.repository;

import com.example.recruitment.entity.ResumeSkill;
import com.example.recruitment.entity.ResumeSkillId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ResumeSkillRepository extends JpaRepository<ResumeSkill, ResumeSkillId> {

	List<ResumeSkill> findByResumeId(Long resumeId);

	/** Deletes some skills of a resume in one statement. */
	@Modifying
	@Query("DELETE FROM ResumeSkill rs WHERE rs.resumeId = :resumeId AND rs.skillId IN :skillIds")
	int removeSkills(@Param("resumeId") Long resumeId, @Param("skillIds") Collection<Long> skillIds);
}
