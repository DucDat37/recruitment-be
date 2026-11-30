package com.example.recruitment.dto.company;

/** The owner or admin who approved or rejected a join request. */
public record JoinReviewerResponse(
		Long userId,
		String fullName
) {
}
