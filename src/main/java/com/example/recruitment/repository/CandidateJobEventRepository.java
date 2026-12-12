package com.example.recruitment.repository;

import com.example.recruitment.entity.CandidateJobEvent;
import com.example.recruitment.entity.enums.JobEventType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;

public interface CandidateJobEventRepository extends JpaRepository<CandidateJobEvent, Long> {

	boolean existsByCandidateIdAndJobIdAndEventTypeAndOccurredAtAfter(Long candidateId, Long jobId,
																	 JobEventType eventType, LocalDateTime after);

	boolean existsByCandidateIdAndJobIdInAndEventType(Long candidateId, Collection<Long> jobIds,
													  JobEventType eventType);

	/** How many events of one type the candidate recorded for a job in one recommendation batch (UC-32). */
	@Query(value = """
			SELECT COUNT(*) FROM candidate_job_events
			WHERE candidate_id = :candidateId AND job_id = :jobId AND event_type = :eventType
			  AND JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.batchId')) = :batchId
			""", nativeQuery = true)
	long countRecommendationEvents(@Param("candidateId") Long candidateId, @Param("jobId") Long jobId,
								   @Param("eventType") String eventType, @Param("batchId") String batchId);
}
