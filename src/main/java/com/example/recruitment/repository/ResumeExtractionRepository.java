package com.example.recruitment.repository;

import com.example.recruitment.entity.ResumeExtraction;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ResumeExtractionRepository extends JpaRepository<ResumeExtraction, Long> {

	/**
	 * The newest extraction of a resume, whatever the model. recruitment-ai embeds the same one
	 * ({@code ORDER BY created_at DESC, id DESC}), and sets {@code created_at} again when it parses a resume again.
	 */
	@EntityGraph(attributePaths = "modelVersion")
	Optional<ResumeExtraction> findFirstByResumeIdOrderByCreatedAtDescIdDesc(Long resumeId);
}
