package com.example.recruitment.repository;

import com.example.recruitment.entity.CandidatePreference;
import org.springframework.data.jpa.repository.JpaRepository;

/** Candidate job preferences keyed by the candidate's user id. */
public interface CandidatePreferenceRepository extends JpaRepository<CandidatePreference, Long> {
}
