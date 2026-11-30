package com.example.recruitment.dto.company;

/** The recruiter who sent a join request, as shown to the company's owner and admins. */
public record JoinRequesterResponse(
		Long userId,
		String email,
		String fullName,
		String jobTitle,
		String phone
) {
}
