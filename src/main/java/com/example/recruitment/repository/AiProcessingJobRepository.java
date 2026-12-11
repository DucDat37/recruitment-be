package com.example.recruitment.repository;

import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiProcessingJobRepository extends JpaRepository<AiProcessingJob, String> {

	boolean existsByResumeIdAndTaskTypeAndStatus(Long resumeId, AiTaskType taskType, AiJobStatus status);

	boolean existsByJobIdAndTaskTypeAndStatus(Long jobId, AiTaskType taskType, AiJobStatus status);

	/** Admin list. A null status matches every job. */
	@Query("""
			SELECT j FROM AiProcessingJob j
			WHERE (:status IS NULL OR j.status = :status)
			""")
	Page<AiProcessingJob> search(@Param("status") AiJobStatus status, Pageable pageable);

	/**
	 * Puts a FAILED job back in the queue and allows one more attempt by raising max_attempts. attempts is kept as
	 * history, and the worker claims the job again while attempts is below max_attempts. Returns 0 when the job is
	 * no longer FAILED. Bulk update: the persistence context is cleared afterwards, so reload the job.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			UPDATE ai_processing_jobs
			   SET status = 'QUEUED',
			       max_attempts = max_attempts + 1,
			       completed_at = NULL,
			       error_message = NULL
			 WHERE id = :id AND status = 'FAILED'
			""", nativeQuery = true)
	int requeueIfFailed(@Param("id") String id);

	/** AI tasks in one status, for the admin dashboard (UC-52). */
	long countByStatus(AiJobStatus status);
}
