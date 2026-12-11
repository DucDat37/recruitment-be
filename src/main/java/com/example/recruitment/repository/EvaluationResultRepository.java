package com.example.recruitment.repository;

import com.example.recruitment.entity.EvaluationResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Evaluation numbers written by recruitment-ai (UC-50). The Java side only reads them. */
public interface EvaluationResultRepository extends JpaRepository<EvaluationResult, Long> {

	Optional<EvaluationResult> findByModelVersionIdAndK(Long modelVersionId, Integer k);
}
