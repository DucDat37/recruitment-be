package com.example.recruitment.repository;

import com.example.recruitment.entity.JobSkill;
import com.example.recruitment.entity.JobSkillId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface JobSkillRepository extends JpaRepository<JobSkill, JobSkillId> {

	List<JobSkill> findByJobId(Long jobId);

	List<JobSkill> findByJobIdIn(Collection<Long> jobIds);

	long countByJobIdAndRequiredTrue(Long jobId);

	/** Deletes every skill of a job in one statement. */
	@Modifying(flushAutomatically = true)
	@Query("DELETE FROM JobSkill js WHERE js.jobId = :jobId")
	int deleteAllOfJob(@Param("jobId") Long jobId);
}
