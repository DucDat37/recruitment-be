package com.example.recruitment.repository;

import com.example.recruitment.entity.MatchResult;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobEventType;
import com.example.recruitment.entity.enums.JobStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Scores written by recruitment-ai (phase 7). */
public interface MatchResultRepository extends JpaRepository<MatchResult, Long> {

	boolean existsByResumeIdAndModelVersionId(Long resumeId, Long modelVersionId);

	/** Whether the resume has been scored again after a batch was generated. */
	boolean existsByResumeIdAndModelVersionIdAndComputedAtAfter(Long resumeId, Long modelVersionId,
																LocalDateTime after);

	/**
	 * The candidates of one recommendation batch (contract section 9A): pairs with a skill in common and a score of at
	 * least {@code minScore}, for jobs anyone may see, that the candidate has not dismissed and has not applied to
	 * (decision P8-4, in any application status). Ordered by score, then by
	 * the newest publication, then by job id. Pass a page of size 20 to take the top items.
	 */
	@Query("""
			SELECT m FROM MatchResult m
			JOIN Job j ON j.id = m.jobId
			WHERE m.resumeId = :resumeId AND m.modelVersionId = :modelVersionId
			  AND m.skillScore > 0 AND m.score >= :minScore
			  AND j.status = :jobStatus AND j.expiresAt > :now
			  AND EXISTS (SELECT c.id FROM Company c WHERE c.id = j.companyId AND c.status = :companyStatus)
			  AND NOT EXISTS (SELECT e.id FROM CandidateJobEvent e
			                  WHERE e.candidateId = :candidateId AND e.jobId = m.jobId AND e.eventType = :dismissed)
			  AND NOT EXISTS (SELECT a.id FROM Application a
			                  WHERE a.candidateId = :candidateId AND a.jobId = m.jobId)
			ORDER BY m.score DESC, j.publishedAt DESC, j.id ASC
			""")
	List<MatchResult> findRecommendable(@Param("resumeId") Long resumeId,
										@Param("modelVersionId") Long modelVersionId,
										@Param("candidateId") Long candidateId,
										@Param("minScore") BigDecimal minScore,
										@Param("jobStatus") JobStatus jobStatus,
										@Param("companyStatus") CompanyStatus companyStatus,
										@Param("dismissed") JobEventType dismissed,
										@Param("now") LocalDateTime now,
										Pageable page);

	/** The score of one resume for one job with one model (UC-29, contract section 9B). */
	Optional<MatchResult> findByResumeIdAndJobIdAndModelVersionId(Long resumeId, Long jobId, Long modelVersionId);

	/** The scores of several resumes for one job, used to show the score of each application. */
	List<MatchResult> findByJobIdAndModelVersionIdAndResumeIdIn(Long jobId, Long modelVersionId,
																Collection<Long> resumeIds);

	/**
	 * One page of the candidates who match a job without having applied (decisions P8-1, P8-12, P8-13): their
	 * profile is discoverable, their account ACTIVE, and their best active resume scores at least {@code minScore}.
	 * Returns the ids of the best {@code match_results} row of each candidate, ordered by score, then candidate id.
	 */
	@Query(value = """
			SELECT ranked.match_id FROM (
			  SELECT m.id AS match_id, m.score AS score, r.candidate_id AS candidate_id,
			         ROW_NUMBER() OVER (PARTITION BY r.candidate_id ORDER BY m.score DESC, m.resume_id ASC) AS rn
			  FROM match_results m
			  JOIN resumes r ON r.id = m.resume_id AND r.deleted_at IS NULL
			  JOIN candidate_profiles p ON p.user_id = r.candidate_id AND p.discoverable = TRUE
			  JOIN users u ON u.id = r.candidate_id AND u.status = 'ACTIVE'
			  WHERE m.job_id = :jobId AND m.model_version_id = :modelVersionId
			    AND NOT EXISTS (SELECT 1 FROM applications a
			                    WHERE a.job_id = m.job_id AND a.candidate_id = r.candidate_id)
			) ranked
			WHERE ranked.rn = 1 AND ranked.score >= :minScore
			ORDER BY ranked.score DESC, ranked.candidate_id ASC
			LIMIT :limit OFFSET :offset
			""", nativeQuery = true)
	List<Number> findDiscoverableMatchIds(@Param("jobId") Long jobId, @Param("modelVersionId") Long modelVersionId,
										  @Param("minScore") BigDecimal minScore, @Param("limit") int limit,
										  @Param("offset") long offset);

	/** How many candidates {@link #findDiscoverableMatchIds} finds in all pages. */
	@Query(value = """
			SELECT COUNT(*) FROM (
			  SELECT r.candidate_id
			  FROM match_results m
			  JOIN resumes r ON r.id = m.resume_id AND r.deleted_at IS NULL
			  JOIN candidate_profiles p ON p.user_id = r.candidate_id AND p.discoverable = TRUE
			  JOIN users u ON u.id = r.candidate_id AND u.status = 'ACTIVE'
			  WHERE m.job_id = :jobId AND m.model_version_id = :modelVersionId
			    AND NOT EXISTS (SELECT 1 FROM applications a
			                    WHERE a.job_id = m.job_id AND a.candidate_id = r.candidate_id)
			  GROUP BY r.candidate_id
			  HAVING MAX(m.score) >= :minScore
			) counted
			""", nativeQuery = true)
	Number countDiscoverableMatches(@Param("jobId") Long jobId, @Param("modelVersionId") Long modelVersionId,
									@Param("minScore") BigDecimal minScore);
}
