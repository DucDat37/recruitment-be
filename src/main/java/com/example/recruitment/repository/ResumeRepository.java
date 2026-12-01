package com.example.recruitment.repository;

import com.example.recruitment.entity.Resume;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Resumes; "active" means not soft deleted ({@code deletedAt} is null). */
public interface ResumeRepository extends JpaRepository<Resume, Long> {

	Optional<Resume> findByIdAndCandidateIdAndDeletedAtIsNull(Long id, Long candidateId);

	Page<Resume> findByCandidateIdAndDeletedAtIsNull(Long candidateId, Pageable pageable);

	long countByCandidateIdAndDeletedAtIsNull(Long candidateId);

	Optional<Resume> findByCandidateIdAndDefaultResumeTrueAndDeletedAtIsNull(Long candidateId);

	/** The newest active resume with the same content, used to report {@code duplicateOf}. */
	Optional<Resume> findFirstByCandidateIdAndSha256AndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long candidateId,
																								  String sha256);

	/** The newest active resume, promoted to default when the default resume is deleted. */
	Optional<Resume> findFirstByCandidateIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long candidateId);
}
