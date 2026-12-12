package com.example.recruitment.repository;

import com.example.recruitment.entity.JobAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Job alerts of candidates (UC-41) and the alerts the scheduler checks (UC-42). */
public interface JobAlertRepository extends JpaRepository<JobAlert, Long> {

	List<JobAlert> findByCandidateIdOrderByCreatedAtDescIdDesc(Long candidateId);

	Optional<JobAlert> findByIdAndCandidateId(Long id, Long candidateId);

	long countByCandidateId(Long candidateId);

	List<JobAlert> findByEnabledTrue();
}
