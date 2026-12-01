package com.example.recruitment.repository;

import com.example.recruitment.entity.CandidateProfile;
import org.springframework.data.jpa.repository.JpaRepository;

/** Candidate profiles keyed by user id; {@code findById} takes the user id. */
public interface CandidateProfileRepository extends JpaRepository<CandidateProfile, Long> {
}
