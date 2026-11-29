package com.example.recruitment.repository;

import com.example.recruitment.entity.RecruiterProfile;
import org.springframework.data.jpa.repository.JpaRepository;

/** Recruiter profiles keyed by user id; {@code findById} and {@code existsById} take the user id. */
public interface RecruiterProfileRepository extends JpaRepository<RecruiterProfile, Long> {
}
