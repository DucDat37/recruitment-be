package com.example.recruitment.repository;

import com.example.recruitment.entity.ModelVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

/** Model versions. Rows are written by recruitment-ai; this repository only reads them. */
public interface ModelVersionRepository extends JpaRepository<ModelVersion, Long> {

	/** The MATCHING version in use: the newest ACTIVE row (contract section 9A). */
	@Query(value = "SELECT * FROM model_versions WHERE task = 'MATCHING' AND status = 'ACTIVE' ORDER BY id DESC LIMIT 1",
			nativeQuery = true)
	Optional<ModelVersion> findActiveMatching();
}
