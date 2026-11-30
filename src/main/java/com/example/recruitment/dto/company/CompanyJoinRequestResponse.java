package com.example.recruitment.dto.company;

import com.example.recruitment.entity.enums.JoinRequestStatus;

import java.time.LocalDateTime;

/** A join request as seen by the company's owner and admins (UC-11). */
public record CompanyJoinRequestResponse(
		Long id,
		JoinRequesterResponse requester,
		String message,
		JoinRequestStatus status,
		String reviewNote,
		JoinReviewerResponse reviewedBy,
		LocalDateTime createdAt,
		LocalDateTime reviewedAt
) {
}
