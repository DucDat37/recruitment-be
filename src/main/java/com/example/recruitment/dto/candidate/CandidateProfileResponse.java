package com.example.recruitment.dto.candidate;

import java.time.LocalDateTime;

/** A candidate's own personal profile (UC-12). */
public record CandidateProfileResponse(
		Long userId,
		String email,
		String fullName,
		String headline,
		String phone,
		String address,
		boolean discoverable,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
) {
}
