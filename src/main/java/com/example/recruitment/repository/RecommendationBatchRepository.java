package com.example.recruitment.repository;

import com.example.recruitment.entity.RecommendationBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RecommendationBatchRepository extends JpaRepository<RecommendationBatch, String> {

	/** The newest batch made for this resume, which is the one shown unless it is stale. */
	Optional<RecommendationBatch> findFirstByCandidateIdAndResumeIdOrderByGeneratedAtDesc(Long candidateId,
																						  Long resumeId);

	/** A batch of this candidate only, so that another candidate's batch id is reported as not found. */
	Optional<RecommendationBatch> findByIdAndCandidateId(String id, Long candidateId);
}
