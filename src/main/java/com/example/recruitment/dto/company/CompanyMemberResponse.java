package com.example.recruitment.dto.company;

import com.example.recruitment.entity.enums.MembershipRole;

import java.time.LocalDateTime;

/** A recruiter who belongs to the company, as shown to its owner and admins (UC-11). */
public record CompanyMemberResponse(
		Long userId,
		String email,
		String fullName,
		String jobTitle,
		String phone,
		MembershipRole membershipRole,
		LocalDateTime joinedAt
) {
}
