package com.example.recruitment.repository;

import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.enums.ModelTask;
import com.example.recruitment.entity.enums.ModelVersionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Model versions. recruitment-ai registers its own rows; the Java side reads them and admins manage them (UC-48). */
public interface ModelVersionRepository extends JpaRepository<ModelVersion, Long> {

	/** The MATCHING version in use: the newest ACTIVE row (contract section 9A). */
	@Query(value = "SELECT * FROM model_versions WHERE task = 'MATCHING' AND status = 'ACTIVE' ORDER BY id DESC LIMIT 1",
			nativeQuery = true)
	Optional<ModelVersion> findActiveMatching();

	/** Admin list. A null {@code task} or {@code status} means no filter. */
	@Query("""
			SELECT m FROM ModelVersion m
			WHERE (:task IS NULL OR m.task = :task)
			  AND (:status IS NULL OR m.status = :status)
			""")
	Page<ModelVersion> search(@Param("task") ModelTask task, @Param("status") ModelVersionStatus status,
							  Pageable pageable);

	boolean existsByModelNameAndVersion(String modelName, String version);

	/**
	 * Every version of one task, locked until the transaction ends. Activation locks the task first, so two
	 * administrators cannot make two versions of the same task ACTIVE at the same time.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT m FROM ModelVersion m WHERE m.task = :task")
	List<ModelVersion> findByTaskForUpdate(@Param("task") ModelTask task);
}
