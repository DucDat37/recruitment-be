package com.example.recruitment.dto.recruiter;

import com.example.recruitment.entity.enums.MembershipRole;

import java.time.LocalDateTime;

/** A recruiter's own profile together with the company they belong to (UC-11). */
public record RecruiterProfileResponse(
		Long userId,
		String email,
		String fullName,
		String jobTitle,
		String phone,
		MembershipRole membershipRole,
		LocalDateTime joinedAt,
		CompanySummaryResponse company
) {
}
