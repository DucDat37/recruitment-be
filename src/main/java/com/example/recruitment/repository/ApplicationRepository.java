package com.example.recruitment.repository;

import java.time.LocalDateTime;
import com.example.recruitment.entity.Application;
import com.example.recruitment.entity.enums.ApplicationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Applications (UC-34 to UC-38). */
public interface ApplicationRepository extends JpaRepository<Application, Long> {

	/** Loads the application and locks its row until the transaction ends, so status changes run one after another. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT a FROM Application a WHERE a.id = :id")
	Optional<Application> findByIdForUpdate(@Param("id") Long id);

	Optional<Application> findByIdAndCandidateId(Long id, Long candidateId);

	Optional<Application> findByJobIdAndCandidateId(Long jobId, Long candidateId);

	Page<Application> findByCandidateIdAndStatusIn(Long candidateId, Collection<ApplicationStatus> statuses,
												   Pageable pageable);

	long countByJobIdAndStatusIn(Long jobId, Collection<ApplicationStatus> statuses);

	/**
	 * Applications of a job, newest first. Used when scores are not shown (the job is no longer visible or no
	 * MATCHING model is active).
	 */
	@Query("""
			SELECT a FROM Application a
			WHERE a.jobId = :jobId AND a.status IN :statuses
			ORDER BY a.appliedAt DESC, a.id DESC
			""")
	List<Application> findForJobByAppliedAt(@Param("jobId") Long jobId,
											@Param("statuses") Collection<ApplicationStatus> statuses,
											Pageable pageable);

	/**
	 * Applications of a job ordered by the score of the submitted resume (decision P8-11): scored applications
	 * first by score, then the others; ties go to the newest application.
	 */
	@Query("""
			SELECT a FROM Application a
			LEFT JOIN MatchResult m
			  ON m.resumeId = a.resumeId AND m.jobId = a.jobId AND m.modelVersionId = :modelVersionId
			WHERE a.jobId = :jobId AND a.status IN :statuses
			ORDER BY CASE WHEN m.score IS NULL THEN 1 ELSE 0 END, m.score DESC, a.appliedAt DESC, a.id DESC
			""")
	List<Application> findForJobByScore(@Param("jobId") Long jobId,
										@Param("statuses") Collection<ApplicationStatus> statuses,
										@Param("modelVersionId") Long modelVersionId,
										Pageable pageable);

	/** The jobs among {@code jobIds} the candidate has applied to, in any status (decision P8-4). */
	@Query("SELECT a.jobId FROM Application a WHERE a.candidateId = :candidateId AND a.jobId IN :jobIds")
	List<Long> findAppliedJobIds(@Param("candidateId") Long candidateId, @Param("jobIds") Collection<Long> jobIds);

	/** Applications submitted since {@code since} (UC-52). */
	long countByAppliedAtAfter(LocalDateTime since);

	/** Applications per status across one recruiter's own jobs (UC-52). */
	@Query("SELECT a.status, COUNT(a) FROM Application a "
			+ "WHERE a.jobId IN (SELECT j.id FROM Job j WHERE j.createdBy = :userId) GROUP BY a.status")
	List<Object[]> countByStatusForCreator(@Param("userId") Long userId);

	/** Rows of (job id, application count) for the given jobs. The list must not be empty. */
	@Query("SELECT a.jobId, COUNT(a) FROM Application a WHERE a.jobId IN :jobIds GROUP BY a.jobId")
	List<Object[]> countByJobIds(@Param("jobIds") Collection<Long> jobIds);
}
