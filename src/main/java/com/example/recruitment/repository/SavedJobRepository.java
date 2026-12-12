package com.example.recruitment.repository;

import com.example.recruitment.entity.SavedJob;
import com.example.recruitment.entity.SavedJobId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Jobs saved by candidates (UC-39). */
public interface SavedJobRepository extends JpaRepository<SavedJob, SavedJobId> {

	boolean existsByCandidateIdAndJobId(Long candidateId, Long jobId);

	/** Removes the saved job and returns how many rows were removed (0 when it was not saved). */
	long deleteByCandidateIdAndJobId(Long candidateId, Long jobId);

	Page<SavedJob> findByCandidateId(Long candidateId, Pageable pageable);
}
