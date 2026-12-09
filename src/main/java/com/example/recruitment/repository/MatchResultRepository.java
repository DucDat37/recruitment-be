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
import java.util.List;

/** Scores written by recruitment-ai (phase 7). */
public interface MatchResultRepository extends JpaRepository<MatchResult, Long> {

	boolean existsByResumeIdAndModelVersionId(Long resumeId, Long modelVersionId);

	/** Whether the resume has been scored again after a batch was generated. */
	boolean existsByResumeIdAndModelVersionIdAndComputedAtAfter(Long resumeId, Long modelVersionId,
																LocalDateTime after);

	/**
	 * The candidates of one recommendation batch (contract section 9A): pairs with a skill in common and a score of at
	 * least {@code minScore}, for jobs anyone may see, that the candidate has not dismissed. Ordered by score, then by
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
}
