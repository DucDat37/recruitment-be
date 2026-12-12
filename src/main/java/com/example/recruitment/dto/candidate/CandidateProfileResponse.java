package com.example.recruitment.dto.candidate;

import java.time.LocalDateTime;

/**
 * A candidate's own personal profile (UC-12).
 *
 * @param avatarUrl public URL of the avatar image; {@code null} when none is set
 */
public record CandidateProfileResponse(
		Long userId,
		String email,
		String fullName,
		String headline,
		String phone,
		String address,
		String avatarUrl,
		boolean discoverable,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
) {
}
