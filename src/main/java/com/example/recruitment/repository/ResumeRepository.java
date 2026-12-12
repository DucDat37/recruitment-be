package com.example.recruitment.repository;

import com.example.recruitment.entity.Resume;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/** Resumes; "active" means not soft deleted ({@code deletedAt} is null). */
public interface ResumeRepository extends JpaRepository<Resume, Long> {

	Optional<Resume> findByIdAndCandidateIdAndDeletedAtIsNull(Long id, Long candidateId);

	Page<Resume> findByCandidateIdAndDeletedAtIsNull(Long candidateId, Pageable pageable);

	long countByCandidateIdAndDeletedAtIsNull(Long candidateId);

	Optional<Resume> findByCandidateIdAndDefaultResumeTrueAndDeletedAtIsNull(Long candidateId);

	/**
	 * The active default resume, locked until the transaction ends, so that two recommendation refreshes of one
	 * candidate run one after another (UC-30).
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM Resume r WHERE r.candidateId = :candidateId AND r.defaultResume = true AND r.deletedAt IS NULL")
	Optional<Resume> findDefaultForUpdate(@Param("candidateId") Long candidateId);

	/** The newest active resume with the same content, used to report {@code duplicateOf}. */
	Optional<Resume> findFirstByCandidateIdAndSha256AndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long candidateId,
																								  String sha256);

	/** The newest active resume, promoted to default when the default resume is deleted. */
	Optional<Resume> findFirstByCandidateIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long candidateId);
}
