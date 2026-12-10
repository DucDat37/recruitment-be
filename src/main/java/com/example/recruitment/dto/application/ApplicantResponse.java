package com.example.recruitment.dto.application;

/**
 * The candidate behind an application, as the recruiter of the job sees them. Applying shares the contact details
 * with the recruiter. The profile fields are null when the candidate has no profile yet.
 */
public record ApplicantResponse(
		Long userId,
		String email,
		String fullName,
		String headline,
		String phone
) {
}
