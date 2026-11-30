package com.example.recruitment.dto.recruiter;

import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.CompanyJoinRequest;
import com.example.recruitment.entity.enums.JoinRequestStatus;

import java.time.LocalDateTime;

/** A join request as seen by the recruiter who sent it. */
public record JoinRequestResponse(
		Long id,
		CompanySummaryResponse company,
		String fullName,
		String jobTitle,
		String phone,
		String message,
		JoinRequestStatus status,
		String reviewNote,
		LocalDateTime createdAt,
		LocalDateTime reviewedAt
) {

	public static JoinRequestResponse from(CompanyJoinRequest request, Company company) {
		return new JoinRequestResponse(request.getId(), CompanySummaryResponse.from(company), request.getFullName(),
				request.getJobTitle(), request.getPhone(), request.getMessage(), request.getStatus(),
				request.getReviewNote(), request.getCreatedAt(), request.getReviewedAt());
	}
}
